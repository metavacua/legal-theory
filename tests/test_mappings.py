"""The registers in mappings/ against the code and the data they describe.

mappings.tsv     what is converted into what, by what, and which kind of equality it is tested under
differences.tsv  the ways the forms differ; a difference that is not listed is a defect
vocabulary.tsv   what becomes of each element, attribute and class of the Legislature's markup

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import collections
import html
import os
import re
import unittest

from lxml import etree

from tools import caml_md, mappings, pubinfo

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LAW = os.path.join(ROOT, 'src', 'law', 'us-ca')
PROTOTYPES = os.path.join(ROOT, 'prototype')


def test_names(suite):
    for t in suite:
        if isinstance(t, unittest.TestSuite):
            yield from test_names(t)
        else:
            yield t.id()[len('tests.'):]


class Registers(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.mappings = mappings.read('mappings.tsv')
        cls.differences = mappings.read('differences.tsv')
        cls.vocabulary = mappings.read('vocabulary.tsv')

    def test_no_field_is_empty_and_ids_are_unique(self):
        for rows in (self.mappings, self.differences):
            ids = [r['id'] for r in rows]
            self.assertEqual(len(ids), len(set(ids)))
        for r in self.mappings + self.differences + self.vocabulary:
            for k, v in r.items():
                self.assertTrue(v and v == v.strip(), (r, k))

    def test_values_are_from_the_closed_lists(self):
        for r in self.mappings:
            self.assertIn(r['layer'], mappings.LAYERS, r['id'])
            self.assertIn(r['equality'], mappings.EQUALITIES, r['id'])
            self.assertIn(r['reversible'], mappings.REVERSIBLE, r['id'])
        for r in self.differences:
            self.assertIn(r['kind'], mappings.KINDS, r['id'])

    def test_every_mapping_id_resolves(self):
        ids = {r['id'] for r in self.mappings}
        for r in self.differences + self.vocabulary:
            self.assertIn(r['mapping'], ids, r)

    def test_every_named_test_exists(self):
        names = set(test_names(unittest.defaultTestLoader.discover(os.path.join(ROOT, 'tests'), top_level_dir=ROOT)))
        for r in self.mappings + self.differences:
            for t in r['test'].split(' '):
                self.assertTrue(t == 'none' or t in names, (r['id'], t))

    def test_every_count_is_the_count_in_the_data(self):
        measured = mappings.measure(LAW, PROTOTYPES)
        self.assertEqual({r['id']: int(r['count']) for r in self.differences}, measured)

    def test_every_element_attribute_and_class_has_a_row_with_its_count(self):
        self.assertEqual({r['item']: int(r['sections']) for r in self.vocabulary}, mappings.vocabulary(LAW))

    def test_the_page_is_what_the_generator_writes(self):
        with open(os.path.join(ROOT, 'mappings', 'README.md'), encoding='utf-8', newline='') as f:
            self.assertTrue(f.read() == mappings.page(self.mappings, self.differences, self.vocabulary))


class NothingElseDiffers(unittest.TestCase):
    """Each comparison allows only the differences the register lists."""

    @classmethod
    def setUpClass(cls):
        cls.files = {}
        for r in mappings.lock(LAW):
            with open(os.path.join(LAW, r['file']), 'rb') as f:
                cls.files[r['law_section_id']] = f.read()

    def test_the_bytes_differ_from_canonical_xml_only_in_the_form_of_empty_elements(self):
        for i, data in self.files.items():
            c14n = etree.tostring(etree.fromstring(data), method='c14n')
            self.assertNotRegex(data, rb'<([\w:]+)[^<>]*></\1>', i)
            self.assertEqual(re.sub(rb'<([\w:]+)([^<>]*)></\1>', rb'<\1\2/>', c14n), data, i)

    def test_the_whitespace_rule_never_changes_the_words(self):
        for i, data in self.files.items():
            x = etree.fromstring(data)
            y = caml_md.normalize(x)
            self.assertEqual(len(x), len(y), i)
            for a, b in zip(x, y):
                self.assertEqual([(e.tag, dict(e.attrib)) for e in a.iter()], [(e.tag, dict(e.attrib)) for e in b.iter()], i)
                self.assertEqual(self.words(a), self.words(b), i)

    @staticmethod
    def words(e):
        return re.split(r'[ \t\r\n]+', ''.join(e.itertext()).strip(' \t\r\n'))

    def test_the_whitespace_rule_applied_twice_changes_nothing_more(self):
        for i, data in self.files.items():
            y = caml_md.normalize(etree.fromstring(data))
            self.assertEqual(caml_md.canonical(y), etree.tostring(y, method='c14n'), i)

    def test_headings_numbers_and_history_lines_come_back_in_the_tables_order(self):
        lock = {r['law_section_id']: r for r in mappings.lock(LAW)}
        nodes = [r for r in pubinfo.read_table(os.path.join(LAW, 'LAW_TOC_TBL.dat'))
                 if r[pubinfo.T_CODE] == 'LAB' and r[pubinfo.T_ACTIVE] == 'Y']
        placed = collections.defaultdict(list)
        for r in pubinfo.read_table(os.path.join(LAW, 'LAW_TOC_SECTIONS_TBL.dat')):
            if r[pubinfo.TS_ID] in lock:
                placed[r[pubinfo.TS_TREEPATH]].append((int(r[pubinfo.TS_SEQUENCE]), r[pubinfo.TS_ID]))
        want = collections.defaultdict(list)
        for r in sorted(nodes, key=lambda r: int(r[pubinfo.T_SEQUENCE])):
            path = r[pubinfo.T_TREEPATH]
            top = want[path.split('.')[0]]
            top.append(('heading', r[pubinfo.T_HEADING]))
            history = (r[pubinfo.T_HISTORY] or '').strip()
            if history and history != 'NULL':
                top.append(('history', history))
            for _, i in sorted(placed[path]):
                top += [('section', lock[i]['section'] + '.', i), ('history', lock[i]['history'])]
        for variant in ('h1-node-heading', 'filename-title'):
            seen = {}
            d = os.path.join(PROTOTYPES, variant, 'LAB')
            for name in sorted(os.listdir(d)):
                if name == 'README.md':
                    continue
                with open(os.path.join(d, name), encoding='utf-8') as f:
                    text = f.read()
                top = re.search(r'^treepath: "([^"]+)"', text, re.M).group(1)
                got = []
                m = re.search(r'^title: "(.*)"$', text, re.M)
                if m:
                    got.append(('heading', re.sub(r'\\(.)', r'\1', m.group(1))))
                for line in text.split('\n'):
                    s = re.match(r'#+ \[([^\]]+)\]\(\S+ "([^"]+)"\) ', line)
                    h = re.match(r'<p class="history">(.*)</p>$', line)
                    if s:
                        got.append(('section', self.unescape(s.group(1)), s.group(2)))
                    elif re.match(r'#+ ', line):
                        got.append(('heading', self.unescape(line.split(' ', 1)[1])))
                    elif h:
                        got.append(('history', html.unescape(h.group(1))))
                seen[top] = got
            self.assertEqual(set(seen), set(want))
            for top in want:
                self.assertEqual(seen[top], want[top], (variant, top))

    @staticmethod
    def unescape(s):
        return html.unescape(re.sub(r'\\([!-/:-@\[-`{-~])', r'\1', s))


if __name__ == '__main__':
    unittest.main()
