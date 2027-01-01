"""Copy sections of California codes from the Legislature's pubinfo archive into src/law/us-ca/.

usage: python3 -E -s -m tools.vendor ARCHIVE OUT_DIR DOWNLOADED CODE [CODE ...]
  ARCHIVE     path to pubinfo_2027.zip, or its https URL (read by range requests)
  OUT_DIR     src/law/us-ca
  DOWNLOADED  the date the archive was downloaded, YYYY-MM-DD
  CODE        LAW_CODE as in CODES_TBL, or ALL

Writes, byte for byte from the archive: the tables CODES_TBL, LAW_SECTION_TBL, LAW_TOC_TBL and LAW_TOC_SECTIONS_TBL,
and OUT_DIR/CODE/<section>.xml for each section the table marks active (ACTIVE_FLG = Y). A section with more than
one active version is filed once per version as <section>~<rest of its LAW_SECTION_TBL id>.xml. A section of the
Constitution is filed as <article>-<section>.xml, with _ for a space in the article: CONS/XIII_A-1.xml. Rewrites the
rows of lock.tsv for the codes given, and SOURCE.txt. Refuses to add codes from an archive whose tables differ from
those already in OUT_DIR, so one folder never holds two releases.
"""
import csv
import datetime
import hashlib
import os
import sys

from tools import pubinfo

LOCK_FIELDS = ('file', 'sha256', 'code', 'section', 'law_section_id', 'history', 'archive_member')


def stem(r):
    """The name a section is cited by: '515.5', or for the Constitution article and section, 'XIII_A-1'."""
    if r[pubinfo.S_CODE] == 'CONS':
        return '%s-%s' % (r[pubinfo.S_ARTICLE].replace(' ', '_'), pubinfo.section_number(r[pubinfo.S_SECTION].split()[-1]))
    return pubinfo.section_number(r[pubinfo.S_SECTION])


def file_names(rows):
    """{law_section_id: file name} for the active rows of one code."""
    count = {}
    for r in rows:
        count[stem(r)] = count.get(stem(r), 0) + 1
    names = {}
    for r in rows:
        rest = r[pubinfo.S_ID][len(r[pubinfo.S_CODE]) + len(r[pubinfo.S_SECTION]):].replace(' ', '_')
        names[r[pubinfo.S_ID]] = stem(r) + ('.xml' if count[stem(r)] == 1 else '~%s.xml' % rest)
    if len({n.lower() for n in names.values()}) != len(names):
        raise SystemExit('two sections would share a file name')
    return names


def main(archive, out, downloaded, codes):
    datetime.date.fromisoformat(downloaded)
    z = pubinfo.open_archive(archive)
    table = pubinfo.parse_table(z.read('LAW_SECTION_TBL.dat'))
    if codes == ['ALL']:
        codes = sorted({r[pubinfo.S_CODE] for r in table if r[pubinfo.S_ACTIVE] == 'Y'})
    lock_path = os.path.join(out, 'lock.tsv')
    kept = []
    if os.path.exists(lock_path):
        with open(lock_path, encoding='utf-8', newline='') as f:
            kept = [r for r in csv.DictReader(f, delimiter='\t') if r['code'] not in codes]
    for t in pubinfo.TABLES if kept else ():
        with open(os.path.join(out, t), 'rb') as f:
            if f.read() != z.read(t):
                raise SystemExit('%s is from another archive: copy every code again, or none' % t)
    # Everything is read and checked before anything is written, so that a code or a
    # file missing from the archive changes nothing. A run stopped while writing leaves files lock.tsv does not match:
    # run it again.
    copies = []
    for code in codes:
        rows = [r for r in table if r[pubinfo.S_CODE] == code and r[pubinfo.S_ACTIVE] == 'Y']
        if not rows:
            raise SystemExit('no active sections for ' + code)
        names = file_names(rows)
        copies.append((code, [(r, code + '/' + names[r[pubinfo.S_ID]], z.read(r[pubinfo.S_LOB])) for r in rows]))
    os.makedirs(out, exist_ok=True)
    digest = {}
    for t in pubinfo.TABLES:
        data = z.read(t)
        with open(os.path.join(out, t), 'wb') as f:
            f.write(data)
        digest[t] = (hashlib.sha256(data).hexdigest(), '%04d-%02d-%02d %02d:%02d' % z.getinfo(t).date_time[:5])
    new = []
    for code, sections in copies:
        d = os.path.join(out, code)
        os.makedirs(d, exist_ok=True)
        for old in os.listdir(d):
            os.remove(os.path.join(d, old))
        for r, name, data in sections:
            with open(os.path.join(out, name), 'wb') as f:
                f.write(data)
            new.append({'file': name, 'sha256': hashlib.sha256(data).hexdigest(), 'code': code,
                        'section': stem(r), 'law_section_id': r[pubinfo.S_ID],
                        'history': r[pubinfo.S_HISTORY], 'archive_member': r[pubinfo.S_LOB]})
    rows = sorted(kept + new, key=lambda r: r['file'])
    with open(lock_path, 'w', encoding='utf-8', newline='') as f:
        w = csv.DictWriter(f, LOCK_FIELDS, delimiter='\t', lineterminator='\n')
        w.writeheader()
        w.writerows(rows)
    if archive.startswith('https://'):
        whole = 'read by HTTP range requests; the whole archive was not hashed'
    else:
        with open(archive, 'rb') as f:
            whole = 'SHA-256 ' + hashlib.sha256(f.read()).hexdigest()
    lines = [
        'Sections of California codes, copied byte for byte from the California Legislature\'s archive',
        pubinfo.URL + ' (Legislative Counsel of California).',
        'Downloaded %s. The archive downloaded: %s.' % (downloaded, whole),
        'The archive\'s address does not always serve the same file, so each section file is pinned in lock.tsv',
        '(SHA-256, the table\'s LAW_SECTION_TBL id, its history line, and the archive member it was copied from).',
        'Each CODE/<section>.xml is the section\'s text in the Legislature\'s CAML markup. Only sections the table marks',
        'active (ACTIVE_FLG = Y) are copied. A section with more than one active version is filed once per',
        'version as <section>~<rest of its LAW_SECTION_TBL id>.xml; a section of the Constitution as',
        'CONS/<article>-<section>.xml.',
        'Some sections take effect after the download: see EFFECTIVE_DATE in LAW_SECTION_TBL.dat, and README.md.',
        'Codes copied: %s.' % ', '.join(sorted({r['code'] for r in rows})),
        'Tables, as in the archive:',
    ] + ['  %s  SHA-256 %s  zip entry time %s' % (t, digest[t][0], digest[t][1]) for t in pubinfo.TABLES]
    with open(os.path.join(out, 'SOURCE.txt'), 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines) + '\n')


if __name__ == '__main__':
    if len(sys.argv) < 5:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4:])
