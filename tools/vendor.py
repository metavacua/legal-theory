"""Copy sections of California codes from the Legislature's pubinfo archive into src/law/us-ca/.

usage: python3 -E -s -m tools.vendor ARCHIVE OUT_DIR CODE [CODE ...]
  ARCHIVE  path to pubinfo_2027.zip, or its https URL (read by range requests)
  OUT_DIR  src/law/us-ca

Writes, byte for byte from the archive: the tables CODES_TBL, LAW_SECTION_TBL, LAW_TOC_TBL and LAW_TOC_SECTIONS_TBL,
and OUT_DIR/CODE/<section>.xml for each section the table marks active (ACTIVE_FLG = Y). A section with two active
versions is filed once per version as <section>~<rest of its LAW_SECTION_TBL id>.xml. Rewrites the rows of lock.tsv
for the codes given, and SOURCE.txt.
"""
import csv
import datetime
import hashlib
import os
import sys

from tools import pubinfo

LOCK_FIELDS = ('file', 'sha256', 'code', 'section', 'law_section_id', 'history', 'archive_member')


def file_names(rows):
    """{law_section_id: file name} for the active rows of one code."""
    count = {}
    for r in rows:
        count[r[pubinfo.S_SECTION]] = count.get(r[pubinfo.S_SECTION], 0) + 1
    names = {}
    for r in rows:
        number = pubinfo.section_number(r[pubinfo.S_SECTION])
        if count[r[pubinfo.S_SECTION]] == 1:
            names[r[pubinfo.S_ID]] = number + '.xml'
        else:
            rest = r[pubinfo.S_ID][len(r[pubinfo.S_CODE]) + len(r[pubinfo.S_SECTION]):]
            names[r[pubinfo.S_ID]] = '%s~%s.xml' % (number, rest)
    if len(set(names.values())) != len(names):
        raise SystemExit('two sections would share a file name')
    return names


def main(archive, out, codes, now=None):
    z = pubinfo.open_archive(archive)
    os.makedirs(out, exist_ok=True)
    digest = {}
    for t in pubinfo.TABLES:
        data = z.read(t)
        with open(os.path.join(out, t), 'wb') as f:
            f.write(data)
        digest[t] = (hashlib.sha256(data).hexdigest(), '%04d-%02d-%02d %02d:%02d' % z.getinfo(t).date_time[:5])
    table = pubinfo.parse_table(z.read('LAW_SECTION_TBL.dat'))
    lock_path = os.path.join(out, 'lock.tsv')
    kept = []
    if os.path.exists(lock_path):
        with open(lock_path, encoding='utf-8', newline='') as f:
            kept = [r for r in csv.DictReader(f, delimiter='\t') if r['code'] not in codes]
    new = []
    for code in codes:
        rows = [r for r in table if r[pubinfo.S_CODE] == code and r[pubinfo.S_ACTIVE] == 'Y']
        if not rows:
            raise SystemExit('no active sections for ' + code)
        names = file_names(rows)
        d = os.path.join(out, code)
        os.makedirs(d, exist_ok=True)
        for old in os.listdir(d):
            os.remove(os.path.join(d, old))
        for r in rows:
            data = z.read(r[pubinfo.S_LOB])
            name = code + '/' + names[r[pubinfo.S_ID]]
            with open(os.path.join(out, name), 'wb') as f:
                f.write(data)
            new.append({'file': name, 'sha256': hashlib.sha256(data).hexdigest(), 'code': code,
                        'section': pubinfo.section_number(r[pubinfo.S_SECTION]), 'law_section_id': r[pubinfo.S_ID],
                        'history': r[pubinfo.S_HISTORY], 'archive_member': r[pubinfo.S_LOB]})
    rows = sorted(kept + new, key=lambda r: r['file'])
    with open(lock_path, 'w', encoding='utf-8', newline='') as f:
        w = csv.DictWriter(f, LOCK_FIELDS, delimiter='\t', lineterminator='\n', quoting=csv.QUOTE_NONE, escapechar='\\')
        w.writeheader()
        w.writerows(rows)
    if archive.startswith('https://'):
        whole = 'read by HTTP range requests; the whole archive was not hashed'
    else:
        with open(archive, 'rb') as f:
            whole = 'SHA-256 ' + hashlib.sha256(f.read()).hexdigest()
    today = now or datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%d')
    lines = [
        'Sections of California codes, copied byte for byte from the California Legislature\'s archive',
        pubinfo.URL + ' (Legislative Counsel of California).',
        'Downloaded %s. The archive downloaded: %s.' % (today, whole),
        'The archive\'s address does not always serve the same file, so each section file is pinned in lock.tsv',
        '(SHA-256, the table\'s LAW_SECTION_TBL id, its history line, and the archive member it was copied from).',
        'Each CODE/<section>.xml is the section\'s text in the Legislature\'s CAML markup. Only sections the table marks',
        'active (ACTIVE_FLG = Y) are copied. A section with two active versions is filed once per version as',
        '<section>~<rest of its LAW_SECTION_TBL id>.xml.',
        'Some sections take effect after the download: see EFFECTIVE_DATE in LAW_SECTION_TBL.dat, and README.md.',
        'Codes copied: %s.' % ', '.join(sorted({r['code'] for r in rows})),
        'Tables, as in the archive:',
    ] + ['  %s  SHA-256 %s  zip entry time %s' % (t, digest[t][0], digest[t][1]) for t in pubinfo.TABLES]
    with open(os.path.join(out, 'SOURCE.txt'), 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines) + '\n')


if __name__ == '__main__':
    if len(sys.argv) < 4:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2], sys.argv[3:])
