"""The Labor Code in src/law/us-ca/ and its Markdown in law/us-ca/.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import contextlib
import csv
import hashlib
import html
import io
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest

from lxml import etree

from tests.rendered import CODE, LAW, ROOT, TREE, committed, rendered
from tools import caml_md, check_tree, pubinfo, render_md, vendor

LINK = re.compile(r'\[([^\[\]]*Section [^\]]*)\]\[([A-Z]+) [^\]]+\]')


def sha256(path):
    with open(path, 'rb') as f:
        return hashlib.sha256(f.read()).hexdigest()


def lock_rows():
    with open(os.path.join(LAW, 'lock.tsv'), encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f, delimiter='\t'))


def vendored_labor_code(law):
    """Make law a folder with the Labor Code alone, in files that can be changed."""
    os.makedirs(law)
    for name in ('SOURCE.txt',) + pubinfo.TABLES:
        shutil.copy(os.path.join(LAW, name), law)
    shutil.copytree(os.path.join(LAW, CODE), os.path.join(law, CODE))
    with open(os.path.join(law, 'lock.tsv'), 'w', encoding='utf-8', newline='') as f:
        w = csv.DictWriter(f, vendor.LOCK_FIELDS, delimiter='\t', lineterminator='\n')
        w.writeheader()
        w.writerows(r for r in lock_rows() if r['code'] == CODE)


class Vendored(unittest.TestCase):
    """Every code in the repository, not only the Labor Code."""

    def test_lock_and_files_are_one_to_one(self):
        rows = lock_rows()
        codes = sorted({r['code'] for r in rows})
        self.assertEqual(sorted(d.name for d in os.scandir(LAW) if d.is_dir()), codes)
        files = sorted('%s/%s' % (code, n) for code in codes for n in os.listdir(os.path.join(LAW, code)))
        self.assertTrue(sorted(r['file'] for r in rows) == files)
        self.assertEqual(len({r['law_section_id'] for r in rows}), len(rows))

    def test_every_file_has_its_locked_sha256(self):
        self.assertEqual([r['file'] for r in lock_rows() if sha256(os.path.join(LAW, r['file'])) != r['sha256']], [])

    def test_lock_is_every_active_section_of_the_table(self):
        rows = lock_rows()
        codes = {r['code'] for r in rows}
        table = pubinfo.read_table(os.path.join(LAW, 'LAW_SECTION_TBL.dat'))
        active = {r[pubinfo.S_ID] for r in table if r[pubinfo.S_CODE] in codes and r[pubinfo.S_ACTIVE] == 'Y'}
        self.assertTrue({r['law_section_id'] for r in rows} == active)
        self.assertEqual(sum(r['code'] == CODE for r in rows), 2673)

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

    def test_the_labor_code_has_no_markup_outside_the_mapping(self):
        for r in lock_rows():
            if r['code'] != CODE:
                continue
            caml_md.normalize(etree.parse(os.path.join(LAW, r['file'])).getroot())


class Tree(unittest.TestCase):
    def test_committed_files_are_exactly_what_the_renderer_writes(self):
        self.assertEqual(sorted(committed()), sorted(rendered()))
        self.assertEqual([n for n, t in rendered().items() if committed()[n] != t], [])

    def test_the_pages_pass_the_long_check(self):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            result = check_tree.main(LAW, TREE, (CODE,))
        self.assertEqual(result, 0, out.getvalue())

    def test_the_long_check_finds_damage(self):
        name = 'LAB/division-2/part-2.md'
        whole = committed()[name]
        for before, after in (('(a)\u2002The Industrial', '(b)\u2002The Industrial'), ('the', 'teh'), ('#sec-511-g\n', '#sec-511-z\n'),
                              ('## [515.]', '## [516.]'), ('by Stats. 2012', 'by Stats. 2013')):
            self.assertTrue(before in whole, before)
            with tempfile.TemporaryDirectory() as d:
                os.makedirs(os.path.join(d, 'src', 'law'))
                os.symlink(LAW, os.path.join(d, 'src', 'law', 'us-ca'))
                tree = os.path.join(d, 'law', 'us-ca')
                shutil.copytree(os.path.join(TREE, CODE), os.path.join(tree, CODE))
                shutil.copy(os.path.join(TREE, 'README.md'), tree)
                with open(os.path.join(tree, name), 'w', encoding='utf-8', newline='') as f:
                    f.write(whole.replace(before, after, 1))
                with contextlib.redirect_stdout(io.StringIO()) as out:
                    self.assertEqual(check_tree.main(LAW, tree, (CODE,)), 1, (before, after))

    def test_the_long_check_finds_an_altered_section_file(self):
        with tempfile.TemporaryDirectory() as d:
            law = os.path.join(d, 'src', 'law', 'us-ca')
            tree = os.path.join(d, 'law', 'us-ca')
            vendored_labor_code(law)
            shutil.copytree(os.path.join(TREE, CODE), os.path.join(tree, CODE))
            shutil.copy(os.path.join(TREE, 'README.md'), tree)
            with open(os.path.join(law, CODE, '1.xml'), 'a') as f:
                f.write('\n')
            open(os.path.join(law, CODE, 'extra.xml'), 'w').close()
            with contextlib.redirect_stdout(io.StringIO()) as out:
                self.assertEqual(check_tree.main(law, tree, (CODE,)), 1)
            self.assertIn('LAB/1.xml: not the file lock.tsv names', out.getvalue())
            self.assertIn('LAB/extra.xml: in only one', out.getvalue())
            self.assertIn(': 2 problems', out.getvalue())

    def test_every_file_ends_with_the_notice_and_says_where_it_is(self):
        for name, text in committed().items():
            self.assertEqual(text.count(render_md.NOTICE), 1, name)
            if name != 'README.md':
                self.assertEqual(text.count(render_md.ADDED + '[California codes]('), 1, name)

    def test_the_renderer_refuses_to_write_beside_the_law_or_over_other_files(self):
        with tempfile.TemporaryDirectory() as d:
            law = os.path.join(d, 'src', 'law', 'us-ca')
            os.makedirs(os.path.join(law, CODE))
            kept = os.path.join(law, CODE, '1.xml')
            open(kept, 'w').close()
            os.symlink(law, os.path.join(d, 'link'))
            for out in (os.path.join(law, CODE), law, os.path.join(d, 'src', 'law', 'new'), os.path.join(d, 'link', CODE)):
                with self.assertRaises(SystemExit) as refused:
                    render_md.write(law, out)
                self.assertIn('own files', str(refused.exception))
            other = os.path.join(d, 'other')
            os.makedirs(other)
            open(os.path.join(other, 'mine.md'), 'w').close()
            with self.assertRaises(SystemExit) as refused:
                render_md.write(law, other)
            self.assertIn('not written by this tool', str(refused.exception))
            self.assertTrue(os.path.isfile(kept) and os.path.isfile(os.path.join(other, 'mine.md')))

    def test_another_pandoc_stops_the_renderer_with_a_message(self):
        with tempfile.TemporaryDirectory() as d:
            stub = os.path.join(d, 'pandoc')
            with open(stub, 'w') as f:
                f.write('#!/bin/sh\necho pandoc 3.2\n')
            os.chmod(stub, 0o755)
            p = subprocess.run([sys.executable, '-E', '-s', '-m', 'tools.render_md', LAW, os.path.join(d, 'out')], cwd=ROOT,
                               env={**os.environ, 'PATH': d + os.pathsep + os.environ['PATH']}, capture_output=True,
                               text=True, timeout=60)
            self.assertEqual(p.returncode, 1)
            self.assertIn('pandoc 3.1.3 is required', p.stderr)
            self.assertFalse(os.path.exists(os.path.join(d, 'out')))

    def test_a_failed_conversion_stops_the_renderer(self):
        with tempfile.TemporaryDirectory() as d:
            law = os.path.join(d, 'src', 'law', 'us-ca')
            vendored_labor_code(law)
            with open(os.path.join(law, 'LAB', '1.xml'), 'w') as f:
                f.write('<caml:Content xmlns:caml="%s"><blink>x</blink></caml:Content>' % caml_md.CAML)
            p = subprocess.run([sys.executable, '-E', '-s', '-m', 'tools.render_md', law, os.path.join(d, 'out')], cwd=ROOT,
                               capture_output=True, text=True, timeout=100)
            self.assertEqual(p.returncode, 1)
            self.assertIn('blink', p.stderr)

    def test_git_keeps_the_line_ends_of_both_folders(self):
        for name, generated in (('src/law/us-ca/LAB/1.xml', 'unspecified'), ('law/us-ca/README.md', 'set')):
            out = subprocess.run(['git', 'check-attr', 'text', 'linguist-generated', '--', name], cwd=ROOT,
                                 capture_output=True, text=True, check=True).stdout
            self.assertEqual(re.findall(r': (\S+)$', out, re.M), ['unset', generated])

    def test_a_section_is_where_the_table_of_contents_puts_it(self):
        text = committed()['LAB/division-2/part-2.md']
        self.assertIn('\n# PART 2. WORKING HOURS', text)
        self.assertIn('\n### [515.](../../../../src/law/us-ca/LAB/515.xml "LAB515.20128202") \u00b7 [leginfo](https://', text)
        self.assertIn('> [DIVISION 2](README.md) > PART 2\n', text)
        self.assertIn('<sup>1</sup>\u2044<sub>40</sub>th of the employee', text)

    def test_headings_go_down_one_level_at_a_time(self):
        for name, text in committed().items():
            levels = [len(m.group(1)) for m in re.finditer(r'^(#+) ', text, re.M)]
            self.assertEqual((levels[0], levels.count(1)), (1, 1), name)
            self.assertTrue(all(b - a <= 1 for a, b in zip(levels, levels[1:])) and max(levels) <= 6, name)

    def test_headings_and_history_lines_are_the_tables_in_its_order(self):
        nodes = sorted((r for r in pubinfo.read_table(os.path.join(LAW, 'LAW_TOC_TBL.dat'))
                        if r[pubinfo.T_CODE] == CODE and r[pubinfo.T_ACTIVE] == 'Y'), key=lambda r: int(r[pubinfo.T_SEQUENCE]))
        table = [l.strip('- ') for l in committed()['LAB/README.md'].split('\n') if re.match(r' *- \[', l)]
        read = [re.match(r'\[(.*)\]\(([^()]+)\)$', l).groups() for l in table]
        unescape = lambda s: re.sub(r'\\([!-/:-@\[-`{-~])', r'\1', s)
        self.assertEqual([unescape(h) for h, _ in read], [r[pubinfo.T_HEADING] for r in nodes])
        for (heading, to), r in zip(read, nodes):
            page, _, anchor = to.partition('#')
            text = committed()[CODE + '/' + page]
            at = text.index('<a id="%s"></a>\n\n' % anchor) if anchor else 0
            m = re.compile(r'^#+ (.*)\n\n(?:<p class="history">(.*)</p>)?', re.M).search(text, at)
            self.assertEqual(m.group(1), heading)
            history = r[pubinfo.T_HISTORY].strip()
            self.assertEqual(html.unescape(m.group(2) or ''), '' if history == 'NULL' else history)

    def test_references_found_by_reading_to_cite_another_law_are_unlinked(self):
        # The 2,434 bare "Section N" links of commit 3dcb0fa were read in context; these 67 were wrong, the rest right.
        with open(os.path.join(ROOT, 'tests', 'data', 'lab-links-to-refuse.tsv'), encoding='utf-8', newline='') as f:
            refuse = list(csv.DictReader(f, delimiter='\t', quoting=csv.QUOTE_NONE))
        self.assertEqual(len(refuse), 67)
        refuse = {(r['before'], r['reference'], r['after']) for r in refuse}
        linked, seen = set(), ''
        plain = lambda s: LINK.sub(r'\1', re.sub(r'<a id="[^"]*"></a>', '', s))
        for text in committed().values():
            seen += plain(text)
            for line in text.split('\n'):
                for m in LINK.finditer(line):
                    if m.group(2) != CODE:
                        continue  # the references listed were wrong as links into the Labor Code
                    words, at = m.group(1), m.group(1).index('Section ')
                    linked.add((plain(line[:m.start()] + words[:at])[-40:], words[at:], plain(line[m.end():])[:60]))
        self.assertGreater(len(linked), 2000)
        self.assertEqual(refuse & linked, set())
        self.assertEqual([r for r in refuse if ''.join(r) not in seen], [])


if __name__ == '__main__':
    unittest.main()
