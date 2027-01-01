"""The names and the cutting of the tree.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import unittest

from tools import layout


def node(heading, *children, size=0, number=None):
    n = layout.Node('GOV', '', 1, heading, '', children=list(children), size=size)
    for c in children:
        c.parent = n
    if number:
        n.sections = [layout.Section(number, 'GOV', number.replace('/', '~'), number.split('/')[0], '', '', '', 1)]
    return n


class Names(unittest.TestCase):
    def test_from_the_heading(self):
        for heading, name in (('PART 2.8. CIVIL RIGHTS DEPARTMENT [12900. - 12999.]', 'part-2.8'),
                              ('ARTICLE XIII A [TAX LIMITATION] [Section 1 - Sec. 7]', 'article-xiii-a'),
                              ('CHAPTER 4a. Name [1. - 2.]', 'chapter-4a'),
                              ('GENERAL PROVISIONS [1. - 29.5.]', 'general-provisions'),
                              ('PREAMBLE: We, the People', 'preamble')):
            self.assertEqual(layout.node_name(heading), name)

    def test_nodes_that_share_a_name(self):
        nodes = [node('TITLE 14. A', number='5'), node('TITLE 14. B', number='9'), node('TITLE 15. C')]
        layout._name_children(nodes)
        self.assertEqual([n.name for n in nodes], ['title-14-from-5', 'title-14-from-9', 'title-15'])
        nodes = [node('PART 1. A', number='5/1'), node('PART 1. B', number='5/2')]
        layout._name_children(nodes)
        self.assertEqual([n.name for n in nodes], ['part-1-from-5~1', 'part-1-from-5~2'])


class Cutting(unittest.TestCase):
    def test_a_node_over_the_limit_becomes_a_folder(self):
        big = node('PART 1. A', node('CHAPTER 1. A'), node('CHAPTER 2. B'), size=layout.SPLIT + 1)
        small = node('PART 2. B', node('CHAPTER 1. A'), size=10)
        top = node('DIVISION 1. X', big, small)
        for n in (top, big, small):
            layout._name_children(n.children)
        top.name = 'division-1'
        layout._place(top, 'GOV')
        self.assertEqual([n.page for n in (top, big, *big.children, small, *small.children)],
                         ['GOV/division-1/README.md', 'GOV/division-1/part-1/README.md', 'GOV/division-1/part-1/chapter-1.md',
                          'GOV/division-1/part-1/chapter-2.md', 'GOV/division-1/part-2.md', 'GOV/division-1/part-2.md'])
        self.assertFalse(small.children[0].owns_page)


if __name__ == '__main__':
    unittest.main()
