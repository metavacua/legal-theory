"""Copying from an archive: names, lock.tsv and SOURCE.txt, tried on a small made-up archive.

Run from the repository root: python3 -I -m unittest discover -s tests -t .
"""
import csv
import os
import tempfile
import unittest
import zipfile

from tools import pubinfo, vendor


def row(code, number, rest, article='NULL', history='Enacted.'):
    r = ['NULL'] * 16
    r[pubinfo.S_ID], r[pubinfo.S_CODE], r[pubinfo.S_SECTION] = code + number + rest, code, number
    r[pubinfo.S_ARTICLE], r[pubinfo.S_HISTORY], r[pubinfo.S_ACTIVE] = article, history, 'Y'
    r[pubinfo.S_LOB] = '%s_%s.lob' % (code, abs(hash((code, number, rest))))
    return r


ROWS = [
    row('CIV', '1.', '18721', history='In the text, "this measure" refers to Prop. 51.'),
    row('CIV', '[671.]', '18722', history='Amended by Section 46\\nof Stats. 2026.'),
    row('GOV', '65852.28.', '20261', history='a'), row('GOV', '65852.28.', '20262', history='b'),
    row('GOV', '65852.28.', '20263', history='c'),
    row('PEN', '622½.', '18991'),
    row('CONS', 'SECTION 5.', '19761.XIV', 'XIV'), row('CONS', 'Section 5.', '19502.XXXIV', 'XXXIV'),
    row('CONS', 'SEC. 6½.', '18793.XIII A', 'XIII A'),
]


def archive(path, rows, extra=b''):
    with zipfile.ZipFile(path, 'w') as z:
        z.writestr('LAW_SECTION_TBL.dat', '\n'.join('\t'.join('`%s`' % f for f in r) for r in rows).encode() + extra)
        for t in pubinfo.TABLES:
            if t != 'LAW_SECTION_TBL.dat':
                z.writestr(t, b'')
        for r in rows:
            z.writestr(r[pubinfo.S_LOB], r[pubinfo.S_ID].encode())


class Vendor(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.zip, self.out = os.path.join(self.tmp.name, 'a.zip'), os.path.join(self.tmp.name, 'out')
        archive(self.zip, ROWS)

    def lock(self):
        with open(os.path.join(self.out, 'lock.tsv'), encoding='utf-8', newline='') as f:
            return {r['law_section_id']: r for r in csv.DictReader(f, delimiter='\t')}

    def test_every_history_line_survives_the_lock(self):
        vendor.main(self.zip, self.out, '2026-12-30', ['ALL'])
        lock = self.lock()
        self.assertEqual({r[pubinfo.S_ID]: r[pubinfo.S_HISTORY] for r in ROWS},
                         {i: r['history'] for i, r in lock.items()})

    def test_names(self):
        vendor.main(self.zip, self.out, '2026-12-30', ['ALL'])
        self.assertEqual(sorted(r['file'] for r in self.lock().values()), sorted([
            'CIV/1.xml', 'CIV/671.xml', 'PEN/622½.xml', 'GOV/65852.28~20261.xml', 'GOV/65852.28~20262.xml',
            'GOV/65852.28~20263.xml', 'CONS/XIV-5.xml', 'CONS/XXXIV-5.xml', 'CONS/XIII_A-6½.xml']))
        for i, r in self.lock().items():
            with open(os.path.join(self.out, r['file']), 'rb') as f:
                self.assertEqual(f.read(), i.encode())

    def test_source_has_the_date_it_is_given(self):
        vendor.main(self.zip, self.out, '2026-12-30', ['CIV'])
        with open(os.path.join(self.out, 'SOURCE.txt'), encoding='utf-8') as f:
            text = f.read()
        self.assertIn('Downloaded 2026-12-30.', text)
        self.assertIn('Codes copied: CIV.', text)

    def test_a_code_can_be_added_from_the_same_archive_but_not_from_another(self):
        vendor.main(self.zip, self.out, '2026-12-30', ['CIV'])
        vendor.main(self.zip, self.out, '2026-12-30', ['PEN'])
        self.assertEqual({r['code'] for r in self.lock().values()}, {'CIV', 'PEN'})
        archive(self.zip, ROWS, b'\n')
        with self.assertRaises(SystemExit) as refused:
            vendor.main(self.zip, self.out, '2027-01-08', ['GOV'])
        self.assertIn('another archive', str(refused.exception))
        vendor.main(self.zip, self.out, '2027-01-08', ['ALL'])

    def files(self):
        out = {}
        for folder, _, names in os.walk(self.out):
            for n in names:
                with open(os.path.join(folder, n), 'rb') as f:
                    out[os.path.relpath(os.path.join(folder, n), self.out)] = f.read()
        return out

    def test_a_run_that_cannot_finish_changes_nothing(self):
        vendor.main(self.zip, self.out, '2026-12-30', ['CIV'])
        before = self.files()
        with self.assertRaises(SystemExit) as refused:
            vendor.main(self.zip, self.out, '2026-12-30', ['GOV', 'XYZ'])
        self.assertIn('no active sections for XYZ', str(refused.exception))
        self.assertEqual(self.files(), before)
        with zipfile.ZipFile(self.zip) as z:
            kept = [(n, z.read(n)) for n in z.namelist()]
        with zipfile.ZipFile(self.zip, 'w') as z:  # the last file of the Government Code is missing
            for name, data in kept:
                if name != ROWS[4][pubinfo.S_LOB]:
                    z.writestr(name, data)
        with self.assertRaises(KeyError):
            vendor.main(self.zip, self.out, '2026-12-30', ['GOV'])
        self.assertEqual(self.files(), before)


if __name__ == '__main__':
    unittest.main()
