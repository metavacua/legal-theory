"""What the conversion may change and what it may not, checked on every committed section.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import collections
import csv
import html
import os
import re
import unittest

from lxml import etree

from tools import caml_md, md_inverse, pubinfo

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LAW = os.path.join(ROOT, 'src', 'law', 'us-ca')
PROTOTYPES = os.path.join(ROOT, 'prototype')


def lock_rows():
    with open(os.path.join(LAW, 'lock.tsv'), encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f, delimiter='\t'))


class NothingElseDiffers(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.files = {}
        for r in lock_rows():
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
        lock = {r['law_section_id']: r for r in lock_rows()}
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


LABEL = re.compile(r'(?:\([A-Za-z0-9]{1,5}\)[ \u25ae]*)+')


def substance(content):
    """What the conversion must keep, one string per block, read without the converter's own normal form.

    Kept: every character of the text in order, emphasis, line breaks, fractions, the blocks and table cells with the
    cells they span, and the en and em spaces of the markup (shown as U+25AE and U+25AF, so that they stay distinct
    from the same characters in the text). Not kept, because they are style: the length of a run of spaces, tabs and
    line breaks, space at the edges of a block, and the attributes for layout (class, width, align, border and the like).
    """
    def walk(e):
        tag = etree.QName(e).localname
        if tag == 'span' and e.get('class') in ('EnSpace', 'EmSpace'):
            return '\u25ae' if e.get('class') == 'EnSpace' else '\u25af'
        inner = (e.text or '') + ''.join(walk(c) + (c.tail or '') for c in e)
        if tag == 'span':
            return inner
        span = '*%s' % e.get('colspan') if e.get('colspan') else ''
        return '\u27e8%s%s\u27e9%s\u27e8/%s\u27e9' % (tag, span, inner, tag)
    blocks = []
    for b in content:
        s = re.sub(r'[ \t\r\n]+', ' ', walk(b))
        blocks.append(re.sub(r'^((?:\u27e8[^\u27e9]*\u27e9)+) | ((?:\u27e8/[^\u27e9]*\u27e9)+)$', r'\1\2', s))
    return blocks


def labels(blocks):
    """The labels at the start of each block, with the space after them: '(h)\u25ae(1)\u25ae'."""
    found = (LABEL.match(re.sub(r'^(?:\u27e8[^\u27e9]*\u27e9 ?)+', '', b)) for b in blocks)
    return [m.group(0).rstrip(' ') for m in found if m]


class SubstanceIsKept(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = {r['law_section_id']: substance(etree.parse(os.path.join(LAW, r['file'])).getroot())
                      for r in lock_rows()}

    def back(self, variant):
        d = os.path.join(PROTOTYPES, variant, 'LAB')
        for name in sorted(os.listdir(d)):
            if name != 'README.md':
                with open(os.path.join(d, name), encoding='utf-8', newline='') as f:
                    yield from md_inverse.sections(f.read())

    def check(self, variant):
        seen = {}
        for i, element in self.back(variant):
            self.assertNotIn(i, seen)
            seen[i] = substance(element)
        self.assertEqual(set(seen), set(self.source))
        for i, blocks in self.source.items():
            self.assertEqual(labels(seen[i]), labels(blocks), i)
            self.assertEqual(seen[i], blocks, i)

    def test_in_h1_node_heading(self):
        self.check('h1-node-heading')

    def test_in_filename_title(self):
        self.check('filename-title')

    def test_the_labels_are_found(self):
        found = [l for blocks in self.source.values() for l in labels(blocks)]
        self.assertGreater(len(found), 10000)
        i = [r['law_section_id'] for r in lock_rows() if r['section'] == '98'][0]
        self.assertIn('(h)\u25ae(1)\u25ae', labels(self.source[i]))


if __name__ == '__main__':
    unittest.main()
