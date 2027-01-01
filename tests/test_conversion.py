"""What the conversion may change and what it may not, checked on every section of the Labor Code and on hard
cases of other codes (tests/rendered.py says what covers the rest).

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import csv
import os
import re
import unittest

from lxml import etree

from tests.rendered import CODE, LAW, TREE, committed
from tools import caml_md, layout, md_inverse


def lock_rows():
    with open(os.path.join(LAW, 'lock.tsv'), encoding='utf-8', newline='') as f:
        return [r for r in csv.DictReader(f, delimiter='\t') if r['code'] == CODE]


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


LABEL = re.compile(r'(?:\([A-Za-z0-9]{1,5}\)[ \u25ae]*)+')


def substance(content):
    """What the conversion must keep, one string per block, read without the converter's own normal form.

    Kept: every character of the text in order, emphasis, line breaks, fractions, the blocks and table cells with the
    cells they span, and the en, em and thin spaces of the markup (shown as U+25AE, U+25AF and U+25AD, so that they stay distinct
    from the same characters in the text). Not kept, because they are style: the length of a run of spaces, tabs and
    line breaks, space at the edges of a block or a fraction's parts, and the attributes for layout (class, width, align, border and the like).
    Text and inline markup standing between the blocks is read as a paragraph of its own.
    """
    def walk(e):
        tag = etree.QName(e).localname
        if tag == 'span' and e.get('class') in ('EnSpace', 'EmSpace', 'ThinSpace'):
            return {'EnSpace': '\u25ae', 'EmSpace': '\u25af', 'ThinSpace': '\u25ad'}[e.get('class')]
        inner = (e.text or '') + ''.join(walk(c) + (c.tail or '') for c in e)
        if tag == 'span':
            return inner
        span = '*%s' % e.get('colspan') if e.get('colspan') else ''
        return '\u27e8%s%s\u27e9%s\u27e8/%s\u27e9' % (tag, span, inner, tag)
    def shown(s):
        s = re.sub(r'[ \t\r\n]+', ' ', s)
        s = re.sub(r'(\u27e8(?:Numer|Denomin)ator\u27e9) | (\u27e8/(?:Numer|Denomin)ator\u27e9)', r'\1\2', s)
        blocks.append(re.sub(r'^((?:\u27e8[^\u27e9]*\u27e9)+) | ((?:\u27e8/[^\u27e9]*\u27e9)+)$', r'\1\2', s))

    def end_loose():
        if loose.strip(' \t\r\n'):
            shown('\u27e8p\u27e9%s\u27e8/p\u27e9' % loose.strip(' \t\r\n'))
    blocks, loose = [], content.text or ''
    for b in content:
        if etree.QName(b).localname in ('p', 'table', 'h1') or (etree.QName(b).localname == 'br'
                                                               and not loose.strip(' \t\r\n')):
            end_loose()
            loose = b.tail or ''
            shown(walk(b))
        else:
            loose += walk(b) + (b.tail or '')
    end_loose()
    return blocks


def labels(blocks):
    """The labels at the start of each block, with the space after them: '(h)\u25ae(1)\u25ae'."""
    found = (LABEL.match(re.sub(r'^(?:\u27e8[^\u27e9]*\u27e9 ?)+', '', b)) for b in blocks)
    return [m.group(0).rstrip(' ') for m in found if m]


class SubstanceIsKept(unittest.TestCase):
    def test_text_between_blocks_is_read(self):
        x = etree.fromstring('<c><p/><span class="EnSpace"/>An <i>act</i><p>One</p>two</c>')
        self.assertEqual(substance(x), ['\u27e8p\u27e9\u27e8/p\u27e9', '\u27e8p\u27e9\u25aeAn \u27e8i\u27e9act\u27e8/i\u27e9\u27e8/p\u27e9',
                                        '\u27e8p\u27e9One\u27e8/p\u27e9', '\u27e8p\u27e9two\u27e8/p\u27e9'])

    @classmethod
    def setUpClass(cls):
        cls.source = {r['law_section_id']: substance(etree.parse(os.path.join(LAW, r['file'])).getroot())
                      for r in lock_rows()}

    def test_in_the_tree(self):
        seen = {}
        for text in committed().values():
            for s in md_inverse.sections(text):
                self.assertNotIn(s.id, seen)
                seen[s.id] = substance(s.content)
        self.assertEqual(set(seen), set(self.source))
        for i, blocks in self.source.items():
            self.assertEqual(labels(seen[i]), labels(blocks), i)
            self.assertEqual(seen[i], blocks, i)

    def test_the_labels_are_found(self):
        found = [l for blocks in self.source.values() for l in labels(blocks)]
        self.assertGreater(len(found), 10000)
        i = [r['law_section_id'] for r in lock_rows() if r['section'] == '98'][0]
        self.assertIn('(h)\u25ae(1)\u25ae', labels(self.source[i]))


# Found by converting the whole archive: what in them is unlike the Labor Code.
HARD = {
    'EDC/87162.xml': 'text outside a paragraph', 'PEN/2635.xml': 'a span outside a paragraph',
    'PROB/6240.xml': 'pages missing from the archive', 'VEH/36005.xml': 'a fraction with line breaks inside',
    'GOV/23110.xml': 'the name of an entity in the text', 'PEN/622\u00bd.xml': 'a fraction sign in the number',
    'GOV/23136.xml': 'not in the form of Canonical XML', 'PROB/4701.xml': 'emphasis that begins with a space',
    'BPC/22949.61.xml': 'empty emphasis', 'INS/1647.5.xml': 'an unused namespace', 'CONS/XIII_A-1.xml': 'the Constitution',
    'WAT/31142.39.xml': 'a stray space in its id in the table of contents', 'CIV/802.xml': 'a number in brackets',
}


class HardCases(unittest.TestCase):
    def test_each_comes_back_from_its_page(self):
        law = layout.load(LAW)
        if set(law.tops) == {CODE}:
            self.skipTest('only the Labor Code is in the repository')
        by_file = {s.file: s for s in law.sections.values()}
        for file, why in HARD.items():
            s = by_file[file]
            with open(os.path.join(TREE, s.node.page), encoding='utf-8', newline='') as f:
                found = [x for x in md_inverse.sections(f.read()) if x.id == s.id]
            self.assertEqual([x.number for x in found], [s.title], (file, why))
            source = etree.parse(os.path.join(LAW, file)).getroot()
            self.assertEqual(substance(found[0].content), substance(source), (file, why))
            self.assertEqual(caml_md.canonical(found[0].content), caml_md.canonical(source), (file, why))


if __name__ == '__main__':
    unittest.main()
