"""Which references are linked, and to what, on a small made-up law.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import unittest

from tools import layout, links

CODES = {'GOV': 'Government Code', 'CCP': 'Code of Civil Procedure', 'PEN': 'Penal Code', 'FAM': 'Family Code',
         'HSC': 'Health and Safety Code', 'CONS': 'California Constitution'}


def law():
    sections, numbers = {}, {}
    for code, number in [(c, n) for c in CODES if c != 'CONS' for n in ('3', '4', '6', '11340', '515.5')] + [
            ('CONS', 'XIII_D-4'), ('CONS', 'XIII_D-6'), ('CONS', 'I-3'), ('PEN', '12'), ('PEN', '12')]:
        s = layout.Section('%s%s/%d' % (code, number, len(sections)), code, number, number, number + '.', '', '', 1)
        sections[s.id] = s
        numbers.setdefault((code, number), []).append(s)
    return layout.Law('', CODES, {c: [] for c in CODES if c != 'HSC'}, {}, sections, numbers)


LAW = law()
READER = links.Reader(LAW, {LAW.numbers['GOV', '6'][0].id: ({('a',), ('a', '1')}, set(), True)})


def read(text, code='GOV'):
    """['GOV 6(a)' or None] for each reference in text, standing in a section of code."""
    out = []
    for m in links.REFERENCE.finditer(text.translate(links.SPACES)):
        to, path = READER.resolve(text, m, LAW.numbers[code, 'I-3' if code == 'CONS' else '3'][0],
                                  bool(links.SURVEY.search(text)))
        out.append(to and '%s %s%s' % (to.code, to.number, ''.join('(%s)' % p for p in path)))
    return out


class Links(unittest.TestCase):
    def check(self, text, *want, code='GOV'):
        self.assertEqual(read(text, code), list(want), text)

    def test_the_law_named_after(self):
        self.check('under Section 4 of the Penal Code.', 'PEN 4')
        self.check('under Section 4 of the Code of Civil Procedure.', 'CCP 4')
        self.check('under Section 4, Penal Code, or', 'PEN 4')
        self.check('(Chapter 3.5 (commencing with Section 11340) of Part 1 of Division 3 of the Family Code)', 'FAM 11340')
        self.check('Section 3 or 4 of the Penal Code', 'PEN 3')
        self.check('Section 4 of this code', 'GOV 4')

    def test_the_law_named_before(self):
        self.check('Penal Code Section 4 applies', 'PEN 4')

    def test_no_law_named(self):
        self.check('as defined in Section 515.5.', 'GOV 515.5')
        self.check('Division 2 (commencing with Section 4).', 'GOV 4')

    def test_subdivisions(self):
        self.check('paragraph (1) of subdivision (a) of Section 6 applies', 'GOV 6(a)(1)')
        self.check('Section 6(a)(1) applies', 'GOV 6(a)(1)')
        self.check('subdivision (z) of Section 6 applies', None)
        self.check('subdivision (z) of Section 6 of the Government Code', 'GOV 6')

    def test_the_constitution(self):
        self.check('Section 4 of Article XIII D of the California Constitution', 'CONS XIII_D-4')
        self.check('Section 4 of Article XIII\u2009D of the California Constitution', 'CONS XIII_D-4')
        self.check('Section 4 of Article XIII<span>&#x2009;</span>D of the California Constitution', 'CONS XIII_D-4')
        self.check('Section 4 or 6 of Article XIII\u2009D of the California Constitution', 'CONS XIII_D-4')
        self.check('Section 3 of Article I of the United States Constitution', None)

    def test_a_constitution_article_is_never_the_citing_code(self):
        for gap in (' \u2009', '\u2009', ' <span>&#x2009;</span> ', '  '):
            self.check('Section 4 of Article XIII%sD of the California Constitution' % gap, 'CONS XIII_D-4')
        self.check('Section 4 of Article XIII\u2009D, a local jurisdiction', None)
        self.check('Section 4 of Article VI may be adopted', None)
        self.check('Section 6 of Article II or Section 4 of Article XIII D of the California Constitution', None, 'CONS XIII_D-4')
        self.check('pursuant to Section 4 of Article XIII D.', 'CONS XIII_D-4', code='CONS')
        self.check('Section 3 of Article I of the United States Constitution', None, code='CONS')
        self.check('Section 4 of the Penal Code', 'PEN 4', code='CONS')

    def test_another_law_is_not_linked(self):
        for text in ('Section 6 of the Federal Act', 'Section 4 of Title 15 of the United States Code',
                     'Section 3 of Title 8 of the California Code of Regulations', 'former Section 4',
                     'Section 2(a) of the Act, and the federal Act in Section 3', 'the Act (Section 4) and',
                     'Section 4, Chapter 265, Statutes of 1974', 'Section 4 of Chapter 265 of the Statutes of 1974',
                     'Title 26 U.S.C. Section 4'):
            self.assertEqual(set(read(text)), {None}, text)

    def test_mistakes_found_by_reading_a_sample_of_every_code(self):
        self.check('Section 3, and following, of the Penal Code', 'PEN 3')
        for text in ('Chapter 3.5 (commencing with Section 11340) as required by subdivision (c) of Section 6 of the Penal Code',
                     'Section 3-3801(d) of Chapter 2-38', 'Section 4-115 of the Building Standards', 'the Section 3, Township 8 South',
                     'the eastern quarter corner of the aforesaid Section 3',
                     'Section 4, as that section read on June 1, 2001', 'Part 6 (commencing with Section 4) as added by Chapter 9'):
            self.assertIsNone((read(text) or [None])[0], text)

    def test_refused_for_other_reasons(self):
        self.check('Section 4 of the Health and Safety Code', None)   # not in the repository
        self.check('Section 999 applies', None)                       # no such section
        self.check('Section 12 of the Penal Code', None)              # two versions
        self.check('Section 3 and Section 4 of the Penal Code', None, 'PEN 4')
        self.check('Section 3 and Section 4 of this code', 'GOV 3', 'GOV 4')
        self.check('Section 515. 5 applies', None)


if __name__ == '__main__':
    unittest.main()
