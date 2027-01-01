"""The root README's way into the law, and the library's front matter page src/law/us-ca/README.md.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import collections
import csv
import os
import re
import shutil
import subprocess
import tempfile
import unittest

import yaml

from tools import md_inverse, pubinfo, render_md

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LAW = os.path.join(ROOT, 'src', 'law', 'us-ca')
FRONT = os.path.join(LAW, 'README.md')
BEGIN, END = '<!-- law-library -->', '<!-- /law-library -->'


def read(path):
    with open(path, encoding='utf-8') as f:
        return f.read()


def links(text):
    """Link destinations as GitHub's parser reads them (cmark-gfm)."""
    return [a.get('href') for a in md_inverse.render(text).iter('a') if a.get('href')]


def heading_ids(text):
    """GitHub's ids for the headings: lower case, punctuation other than - and _ dropped, spaces to -."""
    return {re.sub(r'[^\w\- ]', '', h.lower()).replace(' ', '-')
            for h in re.findall(r'^#{1,6} (.+)$', text, re.M)}


class RootReadme(unittest.TestCase):
    def setUp(self):
        self.text = read(os.path.join(ROOT, 'README.md'))

    def test_the_library_has_one_marked_place(self):
        self.assertEqual((self.text.count(BEGIN), self.text.count(END)), (1, 1))
        self.assertLess(self.text.index(BEGIN), self.text.index(END))

    def test_says_how_to_run_the_tools_and_tests(self):
        block = self.text.split(BEGIN)[1].split(END)[0]
        for words in ('requirements-dev.txt', 'python3 -I -m unittest discover -s tests -t .', 'tools.vendor',
                      'tools.render_md', 'tools.check_tree'):
            self.assertIn(words, block)

    def test_links_to_the_table_of_contents_and_the_front_matter(self):
        found = links(self.text)
        self.assertIn('src/law/us-ca/README.md', found)
        self.assertIn('law/us-ca/README.md', found)
        self.assertIn('src/law/us-ca/README.md#table-of-contents', found)

    def test_relative_links_resolve(self):
        check_links(self, self.text, ROOT)


class FrontMatter(unittest.TestCase):
    def setUp(self):
        self.text = read(FRONT)

    def test_is_what_the_renderer_writes(self):
        self.assertEqual(self.text, render_md.render_index(LAW))

    def test_metadata_block_equals_the_source_and_the_lock(self):
        self.assertTrue(self.text.startswith('---\n'))
        meta = yaml.safe_load(self.text[4:self.text.index('\n---\n', 4)])
        source = read(os.path.join(LAW, 'SOURCE.txt'))
        self.assertIn(meta['source'], source)
        self.assertIn('SHA-256 %s' % meta['archive_sha256'], source)
        self.assertIn('Downloaded %s.' % meta['downloaded'], source)
        with open(os.path.join(LAW, 'lock.tsv'), encoding='utf-8', newline='') as f:
            rows = list(csv.DictReader(f, delimiter='\t'))
        self.assertEqual(meta['codes_committed'], sorted({r['code'] for r in rows}))
        self.assertEqual(meta['sections_committed'], len(rows))

    def test_says_how_many_sections_take_effect_after_the_download(self):
        meta = yaml.safe_load(self.text[4:self.text.index('\n---\n', 4)])
        with open(os.path.join(LAW, 'lock.tsv'), encoding='utf-8', newline='') as f:
            ids = {r['law_section_id'] for r in csv.DictReader(f, delimiter='\t')}
        dates = [r[pubinfo.S_EFFECTIVE][:10] for r in pubinfo.read_table(os.path.join(LAW, 'LAW_SECTION_TBL.dat'))
                 if r[pubinfo.S_ID] in ids]
        later = [d for d in dates if d != 'NULL' and d > meta['downloaded']]
        self.assertEqual(meta['sections_effective_after_download'], len(later))
        self.assertEqual(meta['sections_without_effective_date'], dates.count('NULL'))
        # Counted by lock.tsv's section: the Constitution repeats its numbers from article to article.
        with open(os.path.join(LAW, 'lock.tsv'), encoding='utf-8', newline='') as f:
            rows = list(csv.DictReader(f, delimiter='\t'))
        versions = collections.Counter((r['code'], r['section']) for r in rows)
        number = {r['law_section_id']: (r['code'], r['section']) for r in rows}
        alone = sum(versions[number[r[pubinfo.S_ID]]] == 1 for r in pubinfo.read_table(os.path.join(LAW, 'LAW_SECTION_TBL.dat'))
                    if r[pubinfo.S_ID] in ids and r[pubinfo.S_EFFECTIVE] != 'NULL'
                    and r[pubinfo.S_EFFECTIVE][:10] > meta['downloaded'])
        self.assertIn('For %d of them the archive has no other version' % alone, self.text)
        for d in sorted(set(later)):
            self.assertIn('%d on %s' % (later.count(d), d), self.text)

    def test_the_copy_is_named_by_its_release_not_called_current(self):
        root = read(os.path.join(ROOT, 'README.md')).split(BEGIN)[1].split(END)[0]
        for text in (self.text, root, read(os.path.join(LAW, 'SOURCE.txt'))):
            self.assertNotRegex(text.lower(), r'\bcurrent\b')
        self.assertIn('pubinfo_2027.zip', root)
        self.assertIn('2026-12-30', root)

    def test_the_archive_hash_is_the_archives_or_is_said_to_be_missing(self):
        with tempfile.TemporaryDirectory() as law:
            for name in ('SOURCE.txt', 'lock.tsv') + pubinfo.TABLES:
                shutil.copy(os.path.join(LAW, name), law)
            source = read(os.path.join(law, 'SOURCE.txt'))
            with open(os.path.join(law, 'SOURCE.txt'), 'w', encoding='utf-8') as f:
                f.write(re.sub(r'(The archive downloaded: )SHA-256 \w+', r'\1read by HTTP range requests', source))
            text = render_md.render_index(law)
            self.assertIsNone(yaml.safe_load(text[4:text.index('\n---\n', 4)])['archive_sha256'])
            self.assertIn('the whole archive was not hashed', text)

    def test_warns_what_a_search_and_a_date_do_not_show(self):
        by_id = {r[pubinfo.S_SECTION]: r for r in pubinfo.read_table(os.path.join(LAW, 'LAW_SECTION_TBL.dat'))
                 if r[pubinfo.S_CODE] == 'LAB' and r[pubinfo.S_ACTIVE] == 'Y'}
        self.assertIn('Inoperative January 1, 2027', by_id['2810.8.'][pubinfo.S_HISTORY])
        self.assertIn('Section operative January 1, 2027', by_id['226.7.'][pubinfo.S_HISTORY])
        with open(os.path.join(LAW, 'LAB', '1063.5.xml'), encoding='utf-8') as f:
            self.assertRegex(f.read(), r'December 31, 2014')
        for words in ('Labor Code 226.7', 'Labor Code 2810.8', 'Labor Code 1063.5', 'U+2002', 'id="sec-', 'caml:Fraction',
                      'pandoc -f markdown'):
            self.assertIn(words, self.text)

    def test_the_pandoc_reader_it_names_keeps_the_text_the_other_drops(self):
        page = os.path.join(ROOT, 'law', 'us-ca', 'LAB', 'division-2', 'part-6.md')
        def plain(reader):
            return subprocess.run(['pandoc', '-f', reader, '-t', 'plain', '--wrap=none', page], capture_output=True, text=True,
                                  check=True).stdout
        notice = 'You may cancel this contract and obtain a full refund'
        with open(page, encoding='utf-8') as f:
            self.assertEqual(f.read().count(notice), 1)
        self.assertEqual([plain(r).count(notice) for r in ('gfm', 'markdown')], [0, 1])

    def test_does_not_depend_on_the_generated_files(self):
        with tempfile.TemporaryDirectory() as d:
            law = os.path.join(d, 'a', 'b', 'c')
            os.makedirs(law)
            for name in ('SOURCE.txt', 'lock.tsv') + pubinfo.TABLES:
                shutil.copy(os.path.join(LAW, name), law)
            self.assertTrue(render_md.render_index(law) == self.text)

    def test_other_codes_are_said_to_be_absent_without_a_link(self):
        codes = len(pubinfo.read_table(os.path.join(LAW, 'CODES_TBL.dat')))
        here = len(re.findall(r'\]\(\.\./\.\./\.\./law/us-ca/[A-Z]+/README\.md\)', self.text))
        self.assertGreater(here, 0)
        self.assertEqual(self.text.count('| 0 | not in this repository |'), codes - here)
        self.assertNotIn('/issues/', self.text)

    def test_table_of_contents_lists_every_code_once(self):
        self.assertIn('table-of-contents', heading_ids(self.text))
        for code in ('LAB', 'GOV', 'PEN', 'CONS'):
            self.assertEqual(len(re.findall(r'^\| [^|]* \| %s \|' % code, self.text, re.M)), 1, code)

    def test_relative_links_resolve(self):
        check_links(self, self.text, LAW)


def check_links(test, text, base):
    for href in links(text):
        if re.match(r'^[a-z]+:', href):
            continue
        path, _, frag = href.partition('#')
        full = os.path.normpath(os.path.join(base, path))
        test.assertTrue(os.path.exists(full), href)
        if frag and full.endswith('.md'):
            test.assertIn(frag, heading_ids(read(full)), href)


if __name__ == '__main__':
    unittest.main()
