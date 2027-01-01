"""The reading of subdivision labels: what is placed, and what is refused.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import os
import unittest

from lxml import etree

from tools import subdivisions
from tests.test_pandoc_md import content

LAW = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src', 'law', 'us-ca')


def paths(*paragraphs):
    return ['.'.join(l.path) if l.path else l.reason
            for l in subdivisions.place(content(''.join('<p>%s</p>' % p for p in paragraphs)))]


def section(name):
    return subdivisions.place(etree.parse(os.path.join(LAW, name)).getroot())


class Place(unittest.TestCase):
    def test_usual_order(self):
        self.assertEqual(paths('(a) x', '(1) x', '(A) x', '(i) x', '(I) x', '(II) x', '(ii) x', '(B) x', '(2) x', '(b) x'),
                         ['a', 'a.1', 'a.1.A', 'a.1.A.i', 'a.1.A.i.I', 'a.1.A.i.II', 'a.1.A.ii', 'a.1.B', 'a.2', 'b'])

    def test_labels_in_one_paragraph_start(self):
        self.assertEqual(paths('(a)<span class="EnSpace"/>(1)<span class="EnSpace"/>x', '(2) x'), ['a', 'a.1', 'a.2'])

    def test_letter_i_is_told_from_roman_i_by_what_follows(self):
        self.assertEqual(paths('(h) x')[0], 'no reading')
        letters = ['(%s) x' % c for c in 'abcdefgh']
        self.assertEqual(paths(*letters, '(1) x', '(A) x', '(i) x', '(ii) x')[-2:], ['h.1.A.i', 'h.1.A.ii'])
        self.assertEqual(paths(*letters, '(1) x', '(A) x', '(i) x', '(j) x')[-2:], ['i', 'j'])
        self.assertEqual(paths(*letters, '(1) x', '(A) x', '(i) x')[-1], 'ambiguous')

    def test_refused(self):
        self.assertEqual(paths('(a) x', '(c) x'), ['no reading'] * 2)
        self.assertEqual(paths('(a) \u201cas follows:', '(1) x\u201d', '(b) x'), ['a', 'quoted', 'b'])
        self.assertEqual(paths('(a) x', '(1) x', 'Unlabelled:', '(A) x')[-1], 'list after an unlabelled paragraph')

    def test_a_list_after_an_unlabelled_paragraph_is_refused_at_every_depth(self):
        # Insurance Code 1320: items (1) and (2) hang from a sentence of the whole section, not from (d).
        late = 'list after an unlabelled paragraph'
        self.assertEqual(paths('(a) x', '(b) x', 'The commissioner may disapprove of any form if:', '(1) x', '(2) x'),
                         ['a', 'b', late, late])
        self.assertEqual(paths('(a) x', 'Unlabelled:', '(1) x', '(A) x', '(b) x', '(1) x'),
                         ['a', late, late, 'b', 'b.1'])
        self.assertEqual(paths('(a) x', 'Unlabelled.', '(b) x', '(1) x'), ['a', 'b', 'b.1'])

    def test_letter_in_italics_and_a_label_after_a_line_break(self):
        self.assertEqual(paths(*['(%s) x' % c for c in 'abcdefghijk'], '(<i> l </i>) x')[-1], 'l')
        found = subdivisions.place(content('<p>(a) x<br/>(b) y</p>'))
        self.assertEqual([(l.block, l.path) for l in found], [(0, ('a',)), (None, ('b',))])

    def test_labor_code_98(self):
        placed = ['.'.join(l.path) for l in section('LAB/98.xml') if l.path]
        self.assertIn('h.1', placed)
        self.assertEqual(len(placed), len(set(placed)))

    def test_labor_code_139_2_refuses_the_list_after_an_unlabelled_paragraph(self):
        self.assertIn('list after an unlabelled paragraph', {l.reason for l in section('LAB/139.2.xml')})


if __name__ == '__main__':
    unittest.main()
