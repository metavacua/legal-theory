"""Look up every California code citation of a research corpus in the law library of src/law/us-ca and law/us-ca.

usage: python3 -I tools/corroborate.py REPO DOCS OUT_DIR
  REPO     a folder that holds src/law/us-ca and law/us-ca
  DOCS     the research: a folder of Markdown files
  OUT_DIR  citations.tsv, quotes.tsv and summary.json are written here

Standard library only, and only what the library itself documents: lock.tsv, the section files, the pages and their
anchors. It is written as an outside reader would write it, so that what is awkward here is awkward for any reader.

It checks that a cited section and subdivision are in the release, and whether words quoted on the line of a citation
are in the cited section. It does not judge whether the research reads the law correctly, and
a section in the release is not always in force: see usability/README.md.
"""
import collections
import csv
import json
import os
import re
import sys
import xml.etree.ElementTree as ET

NAMES = {
    'Business and Professions': 'BPC', 'Civil Procedure': 'CCP', 'Civil': 'CIV', 'Commercial': 'COM',
    'Corporations': 'CORP', 'Corporation': 'CORP', 'Education': 'EDC', 'Elections': 'ELEC', 'Evidence': 'EVID',
    'Family': 'FAM', 'Financial': 'FIN', 'Fish and Game': 'FGC', 'Food and Agricultural': 'FAC', 'Government': 'GOV',
    'Harbors and Navigation': 'HNC', 'Health and Safety': 'HSC', 'Insurance': 'INS', 'Labor': 'LAB',
    'Military and Veterans': 'MVC', 'Penal': 'PEN', 'Probate': 'PROB', 'Public Contract': 'PCC',
    'Public Resources': 'PRC', 'Public Utilities': 'PUC', 'Revenue and Taxation': 'RTC',
    'Streets and Highways': 'SHC', 'Unemployment Insurance': 'UIC', 'Vehicle': 'VEH', 'Water': 'WAT',
    'Welfare and Institutions': 'WIC', 'Corp.': 'CORP', 'Corp': 'CORP', 'Lab.': 'LAB', 'Civ.': 'CIV', 'Pen.': 'PEN', 'Fam.': 'FAM',
    'Gov.': 'GOV', "Gov't": 'GOV', 'Bus. and Prof.': 'BPC', 'Ins.': 'INS', 'Evid.': 'EVID', 'Unemp. Ins.': 'UIC'}
ABBREVIATIONS = {c: c for c in set(NAMES.values())}
ABBREVIATIONS.update({'PC': 'PEN', 'B&P': 'BPC'})
OTHER = ('Uniform|Model|Alabama|Alaska|Arizona|Arkansas|Colorado|Connecticut|Delaware|Florida|Georgia|Hawaii|Idaho'
         '|Illinois|Indiana|Iowa|Kansas|Kentucky|Louisiana|Maine|Maryland|Michigan|Minnesota|Mississippi|Missouri'
         '|Montana|Nebraska|Nevada|Ohio|Oklahoma|Oregon|Pennsylvania|Tennessee|Texas|Utah|Vermont|Virginia|Washington'
         '|Wisconsin|Wyoming|New York|New Jersey|New Mexico|Federal')
NAME = '(?:%s)' % '|'.join(sorted(map(re.escape, NAMES), key=len, reverse=True))
# the number needs a look-ahead: "12404.5." ends a sentence, "12404.5" does not
NUM = r'\d+(?:\.\d+)*[a-z]{0,2}(?![\d.]*\w)'
ITEM = r'(?:§{1,2} ?)?%s(?: ?\((?!\d{4})[A-Za-z0-9]{1,4}\))*' % NUM
LIST = r'%s(?:(?: ?[-–—] ?|,? (?:and|&|or|to|through) |, )%s)*' % (ITEM, ITEM)
SIGN = r'(?:§{1,2}|\(?[Ss]ec(?:tions?|\.)\)?)'
ABBR = '(?:%s)' % '|'.join(sorted(map(re.escape, ABBREVIATIONS), key=len, reverse=True))
FORMS = (
    ('name first', re.compile(r'(?P<name>%s) Code(?: ?[-–] ?[A-Z]{2,4})?(?:,| -)? ?(?:§ \(Section\) |%s ?)?(?P<list>%s)'
                              % (NAME, SIGN, LIST))),
    ('number first', re.compile(r'%s ?(?P<list>%s),? (?:\(|of the (?:California )?)(?P<name>%s) Code\b' % (SIGN, LIST, NAME))),
    ('table row', re.compile(r'^\| *(?P<list>(?=§)%s) *\| *(?:Code of )?(?P<name>%s)(?: Code)? *\|' % (LIST, NAME))),
    ('abbreviation', re.compile(r'\b(?P<name>%s) ?(?:§{1,2}|[Ss]ections?) ?(?P<list>%s)' % (ABBR, LIST))))
CONSTITUTION = re.compile(r'(?:\b(?:CA|Cal\.|California)(?: Const(?:itution|\.))?,? [Aa]rt(?:icle|\.)) ?(?P<article>[IVX]+),? ?(?:§|[Ss]ection) ?(?P<section>%s)' % NUM)
OTHER_LAW = re.compile(r'(?:U\.?S\.?C\.?|U\.S\. Code|IRC|C\.?F\.?R\.?|Regs?\.?[^.]{0,12}|Regulations?|Restatement[^§]*|Stat(?:ute)?s?\.?|Law|Act|Ann\.|Const\.[^§]*|Art\. [IVX]+,?|TITLE 47[^§]*|%s[^.;|]{0,40}) ?$' % '(?:%s)' % OTHER)
URLS = re.compile(r'(?:law\.justia\.com/codes/california/(?:\d{4}/)?(?:code-)?(?P<j>[a-z]{2,4})/[^ )\]]*?section-(?P<jn>[\d-]+[a-z]?)'
                  r'|codes\.findlaw\.com/ca/(?P<f>[a-z-]+)-code/(?P<f2>[a-z]+)-sect-(?P<fn>[\d-]+[a-z]?)'
                  r'|lawCode=(?P<l>[A-Z]+)&(?:amp;)?sectionNum=(?P<ln>[\d.]+[a-z]?)|sectionNum=(?P<mn>[\d.]+[a-z]?)&(?:amp;)?lawCode=(?P<m>[A-Z]+))')
CAML = '{http://lc.ca.gov/legalservices/schemas/caml.1#}'
WIDE = {'EnSpace': ' ', 'EmSpace': ' ', 'ThinSpace': ' '}


def plain(s):
    """Lower case, straight quotes, one space, no Markdown marks: the form in which words are compared."""
    s = re.sub(r'\\([^\w\s])', r'\1', s).replace('*', '')
    for a, b in (('“', '"'), ('”', '"'), ('’', "'"), ('‘', "'"), ('—', '-'), ('–', '-')):
        s = s.replace(a, b)
    return re.sub(r'\s+', ' ', s).strip().lower()


def words(s):
    return ' '.join(re.findall(r"[a-z0-9]+", plain(s)))


def xml_text(path):
    out = []

    def walk(e):
        name = e.tag.replace(CAML, '')
        if name in ('p', 'br', 'td', 'tr', 'Fraction'):
            out.append(' ')
        out.append(WIDE.get(e.get('class'), '') if name == 'span' else '')
        out.append(e.text or '')
        for c in e:
            walk(c)
            out.append(c.tail or '')
        if name == 'Numerator':
            out.append('/')
    walk(ET.parse(path).getroot())
    return ''.join(out)


class Library:
    def __init__(self, repo):
        self.law, self.pages = os.path.join(repo, 'src/law/us-ca'), os.path.join(repo, 'law/us-ca')
        self.rows, self.file_of = collections.defaultdict(list), {}
        with open(os.path.join(self.law, 'lock.tsv'), encoding='utf-8', newline='') as f:
            for r in csv.DictReader(f, delimiter='\t'):
                self.rows[r['code'], r['section']].append(r)
        self.codes = {c for c, _ in self.rows}
        # A section number does not say which page it is on: every page has to be read for its anchors.
        self.address = {}
        for folder, _, names in os.walk(self.pages):
            code = os.path.relpath(folder, self.pages).split(os.sep)[0]
            for n in names:
                page = os.path.relpath(os.path.join(folder, n), self.pages)
                with open(os.path.join(folder, n), encoding='utf-8') as f:
                    for a in re.findall(r'<a id="(sec-[^"]+)"></a>', f.read()):
                        self.address[code, a] = page
        self._text = {}

    def text(self, code, section):
        key = code, section
        if key not in self._text:
            self._text[key] = ' '.join(xml_text(os.path.join(self.law, r['file'])) for r in self.rows.get(key, ()))
        return self._text[key]

    def look_up(self, code, section, subs, ends=False):
        """(status, address, code, section). code: 'BPC/GOV' if the words name two and do not say which is meant.

        ends: the number ends a sentence, so its last digits may be the number of a note: the corpus lost its
        superscripts, and "§ 1502.30 This" is § 1502 and note 30. Only the library can tell."""
        options = code.split('/')
        code = next((c for c in options if (c, section) in self.rows), options[0])
        if code not in self.codes:
            return 'code not in the library', '', code, section
        shorter = section.rpartition('.')[0]
        if (code, section) not in self.rows:
            if not ends or (code, shorter) not in self.rows:
                return 'section not in the release', '', code, section
            status, address, code, section = self.look_up(code, shorter, subs)
            return status + ', after dropping a note number', address, code, section
        if len(self.rows[code, section]) > 1:
            return 'several versions', '', code, section
        if ends and not subs and (code, shorter) in self.rows:
            return 'found, or a shorter number with a note number', '%s#sec-%s' % (
                self.address[code, 'sec-' + section], section), code, section
        name = 'sec-' + '-'.join((section,) + subs)
        if (code, name) in self.address:
            return 'found', '%s#%s' % (self.address[code, name], name), code, section
        return 'subdivision has no anchor', '%s#sec-%s' % (self.address[code, 'sec-' + section], section), code, section


def items(text):
    """'§ 350, § 351(a)' -> [('350', ()), ('351', ('a',))]; a range gives its two ends."""
    for m in re.finditer(r'(%s)((?: ?\((?!\d{4})[A-Za-z0-9]{1,4}\))*)' % NUM, text):
        yield m.group(1), tuple(re.findall(r'\(([^)]+)\)', m.group(2))), m.end() == len(text)


def ends(line, at):
    return bool(re.match(r'\s*$|\s+[A-Z]', line[at:]))


def citations(line, carried=None):
    """(form, code, section, subdivisions, the words) for each citation of a line; each place is read once.

    carried: {number: code}, the code a bare "§ 12404" has elsewhere in the corpus, if it has only one there."""
    line = re.sub(r'\\([^\w\s])', r'\1', line).replace('\u00a0', ' ')
    line = re.sub(r'\*+(?=\.\d)', ' ', line).replace('*', '')  # "**§ 51**.6" is § 51 and note 6
    line = re.sub(r'(\w) & (?=\w)', r'\1 and ', line)
    taken = []
    for form, pattern in FORMS:
        for m in pattern.finditer(line):
            if any(a < m.end('list') and m.start('list') < b for a, b in taken):
                continue
            if re.search(r"(?:%s)(?:'s|’s)? (?:Code(?:,| -)? )?$" % OTHER, line[:m.start('name')]):
                continue
            taken.append(m.span('list'))
            code = NAMES.get(m.group('name')) or ABBREVIATIONS[m.group('name')]
            if form == 'number first':
                for more in re.findall(r'^((?:, | and )(?:%s) Code)+' % NAME, line[m.end():]):
                    code += '/' + NAMES[re.search(NAME, more).group(0)]
            for section, subs, last in items(m.group('list')):
                yield form, code, section, subs, m.group(0), last and ends(line, m.end('list'))
    for m in CONSTITUTION.finditer(line):
        yield 'constitution', 'CONS', '%s-%s' % (m.group('article'), m.group('section')), (), m.group(0), False
    if carried:
        for m in re.finditer(r'§{1,2} ?(?P<list>%s)' % LIST, line):
            if any(a < m.end() and m.start() < b for a, b in taken) or OTHER_LAW.search(line[:m.start()]):
                continue
            for section, subs, last in items(m.group('list')):
                if section in carried:
                    yield 'number only', carried[section], section, subs, m.group(0), last and ends(line, m.end())
    for m in URLS.finditer(line):
        if m.group('l') or m.group('m'):
            yield 'url', m.group('l') or m.group('m'), (m.group('ln') or m.group('mn')).rstrip('.'), (), m.group(0), False
        else:
            code = (m.group('j') or m.group('f2')).upper()
            yield 'url', {'EDU': 'EDC', 'BUS': 'BPC'}.get(code, code), (m.group('jn') or m.group('fn')).replace('-', '.'), (), m.group(0), False


def quotations(line):
    """The words between quotation marks. Straight marks are paired from the start of the line; an odd one ends the reading."""
    line = re.sub(r'\\([^\w\s])', r'\1', line).replace('*', '')
    yield from re.findall(r'“([^“”]+)”', line)
    yield from re.split('"', line)[1:-1:2] if line.count('"') % 2 == 0 else ()


def main(repo, docs, out):
    lib = Library(repo)
    cited, quoted, named = [], [], collections.defaultdict(set)
    for folder, _, names in os.walk(docs):
        for name in names:
            if name.endswith('.md'):
                with open(os.path.join(folder, name), encoding='utf-8') as f:
                    for line in f:
                        for _, code, section, _, _, _ in citations(line):
                            named[section].add(code)
    carried = {s: next(iter(c)) for s, c in named.items() if len(c) == 1 and re.match(r'\d{3}', s)}
    for folder, _, names in sorted(os.walk(docs)):
        for name in sorted(n for n in names if n.endswith('.md')):
            path = os.path.join(folder, name)
            rel = os.path.relpath(path, docs)
            with open(path, encoding='utf-8') as f:
                for n, line in enumerate(f, 1):
                    here = []
                    for form, code, section, subs, words_, last in citations(line, carried):
                        status, address, code, section = lib.look_up(code, section, subs, last)
                        kind = 'bibliography' if re.search(r'accessed [A-Z]|https?://', line) else 'text'
                        cited.append((rel, n, kind, form, code, section, ''.join('(%s)' % s for s in subs), status,
                                      address, words_))
                        here.append((code, section))
                    if not here or kind == 'bibliography':
                        continue
                    for q in quotations(line):
                        parts = [p for p in map(words, re.split(r'\.\.\.|…|\[[^\]]*\]', q)) if len(p.split()) >= 4]
                        if not parts:
                            continue
                        hit = [k for k in dict.fromkeys(here) if all(p in words(lib.text(*k)) for p in parts)]
                        quoted.append((rel, n, ', '.join('%s %s' % k for k in dict.fromkeys(here)),
                                       'in %s %s' % hit[0] if hit else 'not in the cited section', q))
    os.makedirs(out, exist_ok=True)
    for name, head, rows in (('citations', 'file line kind form code section subdivision status address words', cited),
                             ('quotes', 'file line cited result quote', quoted)):
        with open(os.path.join(out, name + '.tsv'), 'w', encoding='utf-8', newline='') as f:
            w = csv.writer(f, delimiter='\t', lineterminator='\n')
            w.writerow(head.split())
            w.writerows(rows)
    summary = {'citations': len(cited), 'files': len({r[0] for r in cited}),
               'sections cited': len({(r[4], r[5]) for r in cited}),
               'by status': collections.Counter(r[7] for r in cited),
               'sections by status': collections.Counter(s for _, _, s in {(r[4], r[5], r[7]) for r in cited}),
               'by code': collections.Counter(r[4] for r in cited),
               'by form': collections.Counter(r[3] for r in cited),
               'quotes': collections.Counter(r[3].split()[0] for r in quoted)}
    with open(os.path.join(out, 'summary.json'), 'w', encoding='utf-8') as f:
        json.dump(summary, f, indent=1)
    return summary


if __name__ == '__main__':
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    print(json.dumps(main(*sys.argv[1:]), indent=1))
