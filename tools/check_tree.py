"""Check a whole Markdown tree against the law's files: the long check, for every code.

usage: python3 -E -s -m tools.check_tree LAW_DIR OUT_DIR [CODE ...]
       python3 -E -s -m tools.check_tree --render LAW_DIR OUT_DIR    (several minutes for every code)

For every section file: its SHA-256 is the one in lock.tsv, and no other file is in the code's folder.
For every section: it is on exactly one page; its heading gives the number LAW_SECTION_TBL prints; its history line is
LAW_SECTION_TBL's; its text, read back with GitHub's parser, equals its file (tools/caml_md.canonical).
For every page: each relative link names a file that is there and, with a fragment, one anchor in it; no anchor is
repeated; the page is at most 1 MB, a README.md at most 500 KiB, a folder at most 1,000 entries.
With --render, also: the tree is, byte for byte, what tools/render_md.py writes now.
Exits with status 1 and the first problems if anything is wrong.
"""
import collections
import csv
import hashlib
import multiprocessing
import os
import re
import sys
import tempfile
import urllib.parse

from lxml import etree

from tools import caml_md, md_inverse, pubinfo, render_md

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


def check_hashes(batch):
    bad = []
    for file, want in batch:
        with open(os.path.join(LAW['dir'], file), 'rb') as f:
            if hashlib.sha256(f.read()).hexdigest() != want:
                bad.append('%s: not the file lock.tsv names' % file)
    return bad


def check_files(law_dir, lock):
    """Problems with the files themselves: one missing, one too many."""
    want = {r['file'] for r in lock}
    have = {'%s/%s' % (code, n) for code in {r['code'] for r in lock} for n in os.listdir(os.path.join(law_dir, code))}
    return ['%s: in only one of lock.tsv and its folder' % f for f in sorted(want ^ have)], want & have


def check_rendered(law_dir, out_dir):
    def read(folder):
        out = {}
        for where, _, names in os.walk(folder):
            for n in names:
                with open(os.path.join(where, n), 'rb') as f:
                    out[os.path.relpath(os.path.join(where, n), folder)] = hashlib.sha256(f.read()).digest()
        return out
    with tempfile.TemporaryDirectory() as d:
        render_md.write(law_dir, os.path.join(d, 'law'))
        new, old = read(os.path.join(d, 'law')), read(out_dir)
    return ['%s: not what the renderer writes' % n for n in sorted(new.keys() | old.keys()) if new.get(n) != old.get(n)]


def main(law_dir, out_dir, codes=(), render=False):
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
    problems, files = check_files(law_dir, lock.values())
    bad += problems
    hashes = [(r['file'], r['sha256']) for r in lock.values() if r['file'] in files]
    with multiprocessing.Pool(None, _start, (law_dir, rows)) as pool:
        for problems in pool.imap_unordered(check_hashes, [hashes[i:i + 1000] for i in range(0, len(hashes), 1000)]):
            bad += problems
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
    if render:
        bad += check_rendered(law_dir, out_dir)
    print('%d sections, %d pages, %d bytes, %d different links, largest page %d bytes, widest folder %d entries: %d problems'
          % (len(rows), len(pages), total, count, os.path.getsize(pages[0]), max(folders.values()), len(bad)))
    for b in bad[:40]:
        print(b)
    return 1 if bad else 0


if __name__ == '__main__':
    args = [a for a in sys.argv[1:] if a != '--render']
    render = len(args) < len(sys.argv) - 1
    if len(args) < 2 or (render and len(args) > 2):
        raise SystemExit(__doc__)
    raise SystemExit(main(args[0], args[1], tuple(args[2:]), render))
