"""Check a whole Markdown tree against the law's files: the long check, for every code.

usage: python3 -E -s -m tools.check_tree LAW_DIR OUT_DIR [CODE ...]

For every section: it is on exactly one page; its heading gives the number LAW_SECTION_TBL prints; its history line is
LAW_SECTION_TBL's; its text, read back with GitHub's parser, equals its file (tools/caml_md.canonical).
For every page: each relative link names a file that is there and, with a fragment, one anchor in it; no anchor is
repeated; the page is at most 1 MB, a README.md at most 500 KiB, a folder at most 1,000 entries.
Exits with status 1 and the first problems if anything is wrong.
"""
import collections
import csv
import multiprocessing
import os
import re
import sys
import urllib.parse

from lxml import etree

from tools import caml_md, md_inverse, pubinfo

LAW = {}


def _start(law_dir, rows):
    LAW.update(dir=law_dir, rows=rows)


def check_page(path):
    with open(path, encoding='utf-8') as f:
        text = f.read()
    bad, found = [], []
    size = len(text.encode())
    if size > (500 * 1024 if path.endswith('README.md') else 1_000_000):
        bad.append('%s: %d bytes' % (path, size))
    tree = md_inverse.render(md_inverse.strip_front_matter(text))
    anchors = tree.xpath('//a/@id')
    if len(set(anchors)) != len(anchors):
        bad.append('%s: an anchor is repeated' % path)
    links = {h for h in tree.xpath('//a/@href') if not re.match(r'(?i)[a-z]+:', h)}  # not web addresses
    unresolved = re.search(r'\]\[[A-Z]+ [^\]]*\]', ''.join(tree.itertext()))
    if unresolved:
        bad.append('%s: reference without a definition: %s' % (path, unresolved.group(0)))
    for s in md_inverse.sections(text, tree):
        i = s.id
        found.append(i)
        row = LAW['rows'].get(i)
        if row is None:
            bad.append('%s: unknown section %s' % (path, i))
            continue
        file, number, history = row
        if s.number != number or ' '.join(s.history.split()) != ' '.join(history.split()):
            bad.append('%s: heading or history of %s differs' % (path, i))
        source = etree.parse(os.path.join(LAW['dir'], file)).getroot()
        if caml_md.canonical(s.content) != caml_md.canonical(source):
            bad.append('%s: text of %s differs' % (path, i))
    return path, size, found, set(anchors), links, bad


def main(law_dir, out_dir, codes=()):
    with open(os.path.join(law_dir, 'lock.tsv'), encoding='utf-8', newline='') as f:
        lock = {r['law_section_id']: r for r in csv.DictReader(f, delimiter='\t') if not codes or r['code'] in codes}
    rows = {r[pubinfo.S_ID]: (lock[r[pubinfo.S_ID]]['file'], r[pubinfo.S_SECTION], r[pubinfo.S_HISTORY])
            for r in pubinfo.read_table(os.path.join(law_dir, 'LAW_SECTION_TBL.dat')) if r[pubinfo.S_ID] in lock}
    pages, folders = [], collections.Counter()
    for top in codes or [out_dir]:
        for folder, sub, names in os.walk(os.path.join(out_dir, top) if codes else top):
            folders[folder] = len(sub) + len(names)
            pages += [os.path.join(folder, n) for n in names]
    pages.sort(key=os.path.getsize, reverse=True)
    bad = ['%s: %d entries' % f for f in folders.items() if f[1] > 1000]
    times, anchors, links, total = collections.Counter(), {}, [], 0
    with multiprocessing.Pool(None, _start, (law_dir, rows)) as pool:
        for path, size, found, ids, hrefs, problems in pool.imap_unordered(check_page, pages):
            times.update(found)
            anchors[os.path.normpath(path)] = ids
            links.append((path, hrefs))
            bad += problems
            total += size
    bad += ['section %s is on %d pages' % (i, times[i]) for i in rows if times[i] != 1]
    exists = {}
    count = 0
    for path, hrefs in links:
        for href in hrefs:
            count += 1
            target, _, fragment = urllib.parse.unquote(href).partition('#')
            full = os.path.normpath(os.path.join(os.path.dirname(path), target)) if target else os.path.normpath(path)
            if full not in exists:
                exists[full] = os.path.exists(full)
            if codes and full not in anchors and fragment:
                continue  # a page of a code that is not being checked
            if not exists[full] or (fragment and fragment not in anchors.get(full, ())):
                bad.append('%s: %s leads nowhere' % (path, href))
    print('%d sections, %d pages, %d bytes, %d different links, largest page %d bytes, widest folder %d entries: %d problems'
          % (len(rows), len(pages), total, count, os.path.getsize(pages[0]), max(folders.values()), len(bad)))
    for b in bad[:40]:
        print(b)
    return 1 if bad else 0


if __name__ == '__main__':
    if len(sys.argv) < 3:
        raise SystemExit(__doc__)
    raise SystemExit(main(sys.argv[1], sys.argv[2], tuple(sys.argv[3:])))
