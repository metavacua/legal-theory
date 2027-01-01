"""Can a program, and an agent that has only Read, Grep and a folder listing, use the law library?

The class Missing holds behaviours the library does not have. Such a test passes while the behaviour is missing, fails
when the behaviour is there (the mark is then to be removed), and, unlike expectedFailure, fails on any other exception.
The tests need the packages of requirements-dev.txt. usability/README.md has the numbers and the work-arounds.
"""
import collections
import csv
import datetime
import functools
import glob
import os
import re
import unittest

from tests.rendered import LAW, ROOT, TREE
from tools import corroborate

GREP_LINE = 500  # Claude Code's Grep prints "[Omitted long matching line]" in place of a longer one
READ_FILE = 256 * 1024  # Claude Code's Read refuses a larger file unless it is given a range
LISTING = 1000  # GitHub's contents API returns this many entries of a folder, with no sign that there are more


def missing(test):
    @functools.wraps(test)
    def run(self):
        try:
            test(self)
        except AssertionError:
            return
        self.fail('the library has this behaviour now: remove the mark')
    return run


def setUpModule():
    global LIBRARY, PAGES, ROWS
    LIBRARY = corroborate.Library(ROOT)
    PAGES = {}
    for path in glob.glob(os.path.join(TREE, '**', '*.md'), recursive=True):
        with open(path, encoding='utf-8') as f:
            PAGES[os.path.relpath(path, TREE)] = f.read()
    with open(os.path.join(LAW, 'lock.tsv'), encoding='utf-8', newline='') as f:
        ROWS = list(csv.DictReader(f, delimiter='\t'))


def sections(page):
    """{LAW_SECTION_TBL id: body} of a page, read with one regular expression."""
    heads = list(re.finditer(r'^#+ \[(?:\\.|[^\]\\])*\]\([^ )]+ "([^"]+)"\).*$', page, re.M))
    return {h.group(1): page[h.end():page.index('<p class="history">', h.end())] for h in heads}


class Works(unittest.TestCase):
    def test_a_page_splits_into_its_sections_without_a_markdown_parser(self):
        """The words between a heading and its history line are the words of the section's file."""
        found = {}
        for page in PAGES.values():
            found.update(sections(page))
        self.assertEqual(set(found), {r['law_section_id'] for r in ROWS})
        for r in ROWS:
            body = re.sub(r'\[([^\]]*)\]\[[^\]]*\]', r'\1', found[r['law_section_id']])
            body = re.sub(r'&#x200\d;', ' ', re.sub(r'<(?:br|/?td|/?tr)[^>]*>', ' ', body))
            body = re.sub(r'<[^>]*>', '', body).replace('&amp;', '&')
            source = corroborate.xml_text(os.path.join(LAW, r['file']))
            with self.subTest(r['file']):
                self.assertEqual(corroborate.words(body).replace(' ', ''), corroborate.words(source).replace(' ', ''))

    def test_every_labor_code_citation_of_the_research_has_an_address(self):
        status = collections.Counter()
        for path in glob.glob(os.path.join(ROOT, 'docs', '**', '*.md'), recursive=True):
            with open(path, encoding='utf-8') as f:
                for line in f:
                    for _, code, section, subs, _, last in corroborate.citations(line):
                        if code == 'LAB':
                            status[LIBRARY.look_up(code, section, subs, last)[0]] += 1
        self.assertEqual(set(status), {'found'})
        self.assertGreaterEqual(status['found'], 20)


class Citations(unittest.TestCase):
    """tools/corroborate.py reads the ways the research cites the codes."""

    def read(self, line):
        return [(c, s, subs) for _, c, s, subs, _, _ in corroborate.citations(line)]

    def test_forms(self):
        for line, wanted in (
                ('**California Labor Code § 3351.5(c)**', [('LAB', '3351.5', ('c',))]),
                ('| § 350, § 351 | Labor | Gratuity |', [('LAB', '350', ()), ('LAB', '351', ())]),
                ('Sections 7914 & 7926 (Labor Code). Rides', [('LAB', '7914', ()), ('LAB', '7926', ())]),
                ('(RTC §24406, §24406.5; FAC §54041)', [('RTC', '24406', ()), ('RTC', '24406.5', ()), ('FAC', '54041', ())]),
                ('Civil Code - CIV § 1689 - Codes', [('CIV', '1689', ())]),
                ('California Civil Code § 1605 (2024)', [('CIV', '1605', ())]),
                ('**Civil Code § 51**.6 This', [('CIV', '51', ())]),
                ('California Constitution Art. I §1', [('CONS', 'I-1', ())]),
                ('Texas Penal Code § 1.07', [])):
            with self.subTest(line):
                self.assertEqual(self.read(line), wanted)

    def test_a_note_number_run_into_a_section_number(self):
        self.assertEqual(LIBRARY.look_up('LAB', '2775.47', (), ends=True)[2:], ('LAB', '2775'))
        self.assertEqual(LIBRARY.look_up('LAB', '2775.47', ())[0], 'section not in the release')


class Missing(unittest.TestCase):
    @missing
    def test_every_code_the_research_cites_is_in_the_library(self):
        cited = set()
        for path in glob.glob(os.path.join(ROOT, 'docs', '**', '*.md'), recursive=True):
            with open(path, encoding='utf-8') as f:
                cited.update(c[1].split('/')[0] for line in f for c in corroborate.citations(line))
        self.assertEqual(cited - LIBRARY.codes, set())

    @missing
    def test_a_table_gives_the_page_of_a_section(self):
        """Else every page has to be searched for the anchor."""
        for r in ROWS:
            page = PAGES.get(r.get('page'), '')
            self.assertIn('<a id="sec-%s"></a>' % os.path.splitext(os.path.basename(r['file']))[0], page)

    @missing
    def test_a_table_gives_the_effective_date_of_a_section(self):
        """It is a column of LAW_SECTION_TBL.dat (43 MB) and words in the history line."""
        for r in ROWS:
            words = re.search(r'Effective (\w+ \d+, \d{4})', r['history'])
            if words:
                day = datetime.datetime.strptime(words.group(1), '%B %d, %Y').date().isoformat()
                self.assertEqual(r.get('effective'), day, r['file'])

    @missing
    def test_a_section_number_with_two_versions_has_an_address(self):
        """A citation of Labor Code 1156 has no version, and #sec-1156 is not there."""
        anchors = {a for page in PAGES.values() for a in re.findall(r'<a id="(sec-[^"]+)"', page)}
        self.assertEqual({r['section'] for r in ROWS if 'sec-' + r['section'] not in anchors}, set())

    @missing
    def test_a_label_and_its_words_are_found_with_a_plain_space(self):
        """U+2002 stands between them."""
        self.assertEqual([n for n, page in PAGES.items() if re.search('\\)\u2002', page)], [])

    @missing
    def test_every_line_of_the_law_is_shown_by_grep(self):
        hidden = [line for page in PAGES.values() for line in page.split('\n') if len(line.encode()) > GREP_LINE]
        self.assertEqual(len(hidden), 0)

    @missing
    def test_every_page_is_small_enough_to_read_whole(self):
        self.assertEqual([n for n, page in PAGES.items() if len(page.encode()) > READ_FILE], [])

    @missing
    def test_every_folder_is_listed_whole_by_github(self):
        self.assertEqual([c for c in LIBRARY.codes if len(os.listdir(os.path.join(LAW, c))) > LISTING], [])

    @missing
    def test_the_report_of_unlinked_references_counts_the_plural(self):
        """"Sections 3 and 4" is never linked, and law/us-ca/README.md does not say so."""
        self.assertRegex(PAGES['README.md'], r'(?m)^\|[^|]*plural[^|]*\| *\d+ *\|$')

    @missing
    def test_a_list_numbered_without_brackets_has_addresses_or_is_reported(self):
        """Labor Code 220.2 has the items 1. and 2."""
        page = PAGES[LIBRARY.address['LAB', 'sec-220.2']]
        self.assertTrue('id="sec-220.2-1"' in page or '[LAB 220.2](' in PAGES['README.md'])


if __name__ == '__main__':
    unittest.main()
