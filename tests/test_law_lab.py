"""The Labor Code in src/law/us-ca/ and its Markdown prototypes.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import csv
import hashlib
import os
import re
import tempfile
import unittest

from lxml import etree

from tools import caml_md, md_inverse, pubinfo, render_md

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LAW = os.path.join(ROOT, 'src', 'law', 'us-ca')
CODE = 'LAB'
LINK = re.compile(r'\[(Section [^\]]*)\]\[LAB [^\]]+\]')
PROTOTYPES = os.path.join(ROOT, 'prototype')


def sha256(path):
    with open(path, 'rb') as f:
        return hashlib.sha256(f.read()).hexdigest()


def lock_rows():
    with open(os.path.join(LAW, 'lock.tsv'), encoding='utf-8', newline='') as f:
        return [r for r in csv.DictReader(f, delimiter='\t') if r['code'] == CODE]


class Vendored(unittest.TestCase):
    def test_lock_and_files_are_one_to_one(self):
        rows = lock_rows()
        files = sorted(os.listdir(os.path.join(LAW, CODE)))
        self.assertEqual(sorted(os.path.basename(r['file']) for r in rows), files)
        self.assertEqual(len({r['law_section_id'] for r in rows}), len(rows))

    def test_every_file_has_its_locked_sha256(self):
        for r in lock_rows():
            self.assertEqual(sha256(os.path.join(LAW, r['file'])), r['sha256'], r['file'])

    def test_lock_is_every_active_section_of_the_table(self):
        table = pubinfo.read_table(os.path.join(LAW, 'LAW_SECTION_TBL.dat'))
        active = {r[pubinfo.S_ID] for r in table if r[pubinfo.S_CODE] == CODE and r[pubinfo.S_ACTIVE] == 'Y'}
        self.assertEqual({r['law_section_id'] for r in lock_rows()}, active)
        self.assertEqual(len(active), 2673)

    def test_source_names_the_archive_used(self):
        with open(os.path.join(LAW, 'SOURCE.txt'), encoding='utf-8') as f:
            text = f.read()
        self.assertIn('https://downloads.leginfo.legislature.ca.gov/pubinfo_2027.zip', text)
        self.assertRegex(text, r'SHA-256 [0-9a-f]{64}')

    def test_same_bytes_as_the_copies_saved_in_pr_9_and_10(self):
        # metavacua/legal-theory#9 sources/ca-labor-code/LAB-515.5.xml; #9 and #10 LAB-1171.xml
        self.assertEqual(sha256(os.path.join(LAW, CODE, '515.5.xml')),
                         'dcd6d359b58326c2fc195b67a06cfe4a53563a6040357600ba7d0d66d441bda5')
        self.assertEqual(sha256(os.path.join(LAW, CODE, '1171.xml')),
                         '1aafd629ae8d85829110cf5b22fb1074ae6870847e572046f782811c93a5e06c')

    def test_the_tables_have_the_sha256_of_source_txt(self):
        with open(os.path.join(LAW, 'SOURCE.txt'), encoding='utf-8') as f:
            source = f.read()
        for t in pubinfo.TABLES:
            self.assertIn('%s  SHA-256 %s ' % (t, sha256(os.path.join(LAW, t))), source)

    def test_lock_has_the_history_lines_of_the_table(self):
        table = {r[pubinfo.S_ID]: r[pubinfo.S_HISTORY] for r in pubinfo.read_table(os.path.join(LAW, 'LAW_SECTION_TBL.dat'))}
        for r in lock_rows():
            self.assertEqual(r['history'], table[r['law_section_id']])

    def test_only_markup_the_sections_use_is_accepted(self):
        elements, attributes, classes = set(), {}, {}
        for r in lock_rows():
            for e in etree.parse(os.path.join(LAW, r['file'])).getroot().iterdescendants():
                q = etree.QName(e)
                elements.add((q.namespace, q.localname))
                for k, v in e.attrib.items():
                    attributes.setdefault(caml_md.name(e), set()).add(k)
                    if k == 'class':
                        classes.setdefault(caml_md.name(e), set()).add(v)
        self.assertEqual((elements, attributes, classes),
                         (caml_md.KNOWN, caml_md.KNOWN_ATTRS, caml_md.KNOWN_CLASSES))

    def test_the_labor_code_has_no_markup_outside_the_mapping(self):
        for r in lock_rows():
            caml_md.normalize(etree.parse(os.path.join(LAW, r['file'])).getroot())


class Prototype(unittest.TestCase):
    def files(self, variant):
        d = os.path.join(PROTOTYPES, variant, CODE)
        out = {}
        for name in sorted(os.listdir(d)):
            with open(os.path.join(d, name), encoding='utf-8', newline='') as f:
                out[name] = f.read()
        return out

    def test_committed_files_are_exactly_what_the_renderer_writes(self):
        for variant in render_md.VARIANTS:
            self.assertTrue(self.files(variant) == render_md.render(LAW, CODE, variant), variant)

    def test_every_file_ends_with_the_notice(self):
        for variant in render_md.VARIANTS:
            for name, text in self.files(variant).items():
                if name != 'README.md':
                    self.assertEqual(text.count(render_md.NOTICE), 1, (variant, name))

    def test_the_renderer_refuses_to_write_beside_the_law(self):
        with tempfile.TemporaryDirectory() as d:
            law = os.path.join(d, 'src', 'law', 'us-ca')
            os.makedirs(os.path.join(law, CODE))
            kept = os.path.join(law, CODE, '1.xml')
            open(kept, 'w').close()
            os.symlink(law, os.path.join(d, 'link'))
            for out in (os.path.join(law, CODE), law, os.path.join(d, 'src', 'law', 'new'), os.path.join(d, 'link', CODE)):
                with self.assertRaises(SystemExit) as refused:
                    render_md.write(law, CODE, out, render_md.VARIANTS[0])
                self.assertIn('law', str(refused.exception))
            self.assertTrue(os.path.isfile(kept))

    def test_each_file_gives_back_its_sections_up_to_whitespace(self):
        source = {r['law_section_id']: r['file'] for r in lock_rows()}
        for variant in render_md.VARIANTS:
            seen = set()
            for name, text in self.files(variant).items():
                if name == 'README.md':
                    continue
                for law_section_id, element in md_inverse.sections(text):
                    self.assertNotIn(law_section_id, seen)
                    seen.add(law_section_id)
                    x = etree.parse(os.path.join(LAW, source[law_section_id])).getroot()
                    self.assertEqual(caml_md.canonical(element), caml_md.canonical(x), (variant, law_section_id))
            self.assertEqual(seen, set(source), variant)

    def test_the_fraction_in_section_515_stays_a_fraction(self):
        text = self.files('h1-node-heading')['division-2.md']
        self.assertIn('<sup>1</sup>\u2044<sub>40</sub>th of the employee', text)
        self.assertNotIn('140th', text)

    def test_headings(self):
        for variant in render_md.VARIANTS:
            for name, text in self.files(variant).items():
                levels = [len(m.group(1)) for m in re.finditer(r'^(#{1,6}) ', text, re.M)]
                self.assertTrue(levels, name)
                self.assertTrue(all(b - a <= 1 for a, b in zip(levels, levels[1:])), (variant, name))
                self.assertNotRegex(text, r'(?m)^#{7}', name)
                h1 = levels.count(1)
                if variant == 'h1-node-heading':
                    self.assertEqual((levels[0], h1), (1, 1), name)
                elif name != 'README.md':
                    self.assertRegex(text, r'\A---\ntitle: ', name)

    def test_anchors_unique_and_links_resolve(self):
        for variant in render_md.VARIANTS:
            files = self.files(variant)
            ids = {n: re.findall(r'<a id="([^"]+)"></a>', t) for n, t in files.items()}
            for n, found in ids.items():
                self.assertEqual(len(found), len(set(found)), (variant, n))
            for n, t in files.items():
                for target in re.findall(r'^\[[^\]]+\]: (\S+)', t, re.M) + re.findall(r'^(?:#+ |\s*- )\[.*?(?<!\\)\]\(([^) ]+)', t, re.M):
                    if target.startswith('https://'):
                        continue
                    path, _, frag = target.partition('#')
                    path = path or n
                    if path.endswith('.xml'):
                        full = os.path.normpath(os.path.join(PROTOTYPES, variant, CODE, path))
                        self.assertTrue(os.path.isfile(full), (variant, n, target))
                        continue
                    self.assertTrue(path in files, (variant, n, target))
                    if frag:
                        self.assertTrue(frag in ids[path], (variant, n, target))

    def test_cross_references_link_only_into_the_repository(self):
        for variant in render_md.VARIANTS:
            for n, t in self.files(variant).items():
                for target in re.findall(r'^\[[^\]]+\]: (\S+)', t, re.M):
                    self.assertNotRegex(target, r'^[a-z]+:', (variant, n, target))

    def test_each_section_heading_links_its_file_and_its_leginfo_page(self):
        rows = {r['law_section_id']: r for r in lock_rows()}
        heading = re.compile(r'^#{1,6} \[([^\]]+)\]\((\S+\.xml) "([^"]+)"\) · \[leginfo\]\((\S+)\)$', re.M)
        for variant in render_md.VARIANTS:
            seen = []
            for n, t in self.files(variant).items():
                titled = re.findall(r'^#{1,6} \[.*"\)', t, re.M)
                found = heading.findall(t)
                self.assertEqual(len(found), len(titled), (variant, n))
                for number, xml, law_section_id, url in found:
                    r = rows[law_section_id]
                    self.assertEqual(number, r['section'] + '.')
                    self.assertTrue(xml.endswith('/src/law/us-ca/' + r['file']), xml)
                    self.assertTrue(os.path.isfile(os.path.normpath(os.path.join(PROTOTYPES, variant, CODE, xml))))
                    self.assertEqual(url, render_md.LEGINFO % (CODE, r['section']))
                    seen.append(law_section_id)
            self.assertEqual(sorted(seen), sorted(rows), variant)

    def test_references_found_by_reading_to_cite_another_law_are_unlinked(self):
        # The 2,434 bare "Section N" links of commit 3dcb0fa were read in context; these 67 were wrong, the rest right.
        with open(os.path.join(ROOT, 'tests', 'data', 'lab-links-to-refuse.tsv'), encoding='utf-8', newline='') as f:
            refuse = list(csv.DictReader(f, delimiter='\t', quoting=csv.QUOTE_NONE))
        self.assertEqual(len(refuse), 67)
        refuse = {(r['before'], r['reference'], r['after']) for r in refuse}
        for variant in render_md.VARIANTS:
            linked = []
            for text in self.files(variant).values():
                for line in text.split('\n'):
                    for m in LINK.finditer(line):
                        before, after = LINK.sub(r'\1', line[:m.start()]), LINK.sub(r'\1', line[m.end():])
                        linked.append((before[-40:], m.group(1), after[:60]))
            self.assertEqual(refuse & set(linked), set(), variant)
            self.assertEqual(len(linked), 2464 - 67, variant)

    def test_references_to_codes_not_in_the_repository_are_left_unlinked(self):
        t = '\n'.join(self.files('h1-node-heading').values())
        other = re.findall(r'(?<!\[)Section \d[\d.]*[a-z]?(?:\([A-Za-z0-9]+\))* of the (?!Labor)[A-Z][A-Za-z ]*? Code', t)
        linked = re.findall(r'\[Section [^\]]* of the (?!Labor)[A-Z][A-Za-z ]*? Code\]\[', t)
        self.assertEqual(linked, [])
        print('\nreferences to other codes, unlinked until those codes are in the repository: %d' % len(other))


if __name__ == '__main__':
    unittest.main()
