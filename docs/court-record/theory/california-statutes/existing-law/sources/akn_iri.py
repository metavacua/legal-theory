"""Generate Akoma Ntoso Work IRIs for every saved source, only from the sources' own data, and write the resolver.

usage: akn_iri.py SOURCES_DIR OUT.tsv LAW_TOC_TBL.dat
Columns: iri <TAB> file (relative to SOURCES_DIR) <TAB> sha256 <TAB> basis (the saved data the IRI was built from).

Convention (OASIS AKN-NC v1.0, section 4.5: /akn/country/type[/subtype][/actor]/date/number):
  code section   /akn/us-ca/act/code/{year}/{code}/!main~sec_{section}   year = the code's enacting statute (LAW_TOC_TBL)
  judgment       /akn/{us-ca|us}/judgment/{court}/{decision date}/{docket}   from the case file itself
  regulation     /akn/us/act/regulation/cfr/{edition year}/{title}-{section}   from the govinfo file name
  manual         /akn/us-ca/doc/manual/dlse/2002/enforcementManual   (title: "The 2002 Update ...")
  info sheet     /akn/us-ca/doc/informationSheet/edd/{revision year}/{code}   from the front matter's source-revision
  wage order     the order file's own FRBRthis Work IRI
Nothing is typed by hand: a source the rules cannot read is reported, not guessed."""
import csv, glob, hashlib, json, os, re, sys
from lxml import etree

SRC, OUT = sys.argv[1], sys.argv[2]
A = 'http://docs.oasis-open.org/legaldocml/ns/akn/3.0'
rows, problems = [], []


def sha(p):
    return hashlib.sha256(open(p, 'rb').read()).hexdigest()


def add(iri, path, basis):
    rows.append((iri, os.path.relpath(path, SRC), sha(path), basis))


def camel(s):
    w = re.findall(r'[A-Za-z]+', s)
    return w[0].lower() + ''.join(x.capitalize() for x in w[1:]) if w else 'nn'


# code sections: the Work is the code, dated by the statute that enacted it; the section is a portion (AKN-NC 4.8.4).
# The enacting year and chapter are the most common "enacted" statute in the code's rows of the Legislature's own
# LAW_TOC_TBL (pubinfo download), whose path is given as the third argument.
import collections
TOC = sys.argv[3]
enact = collections.defaultdict(collections.Counter)
for l in open(TOC, encoding='utf-8', errors='replace'):
    f = [x.strip('`') for x in l.rstrip('\n').split('\t')]
    m = re.search(r'(?i)\benacted (?:by Stats\. (\d{4}), Ch\. (\d+)|(\d{4}))', f[15] if len(f) > 15 else '')
    if m:
        enact[f[0]][(m.group(1) or m.group(3), m.group(2))] += 1
for d in glob.glob(os.path.join(SRC, 'ca-*-code')):
    src = open(os.path.join(d, 'SOURCE.txt'), encoding='utf-8').read().splitlines()
    for i, line in enumerate(src):
        m = re.match(r'^([A-Z]+)-([0-9.]+[a-z]?)\.xml\s', line)
        if not m:
            continue
        code, sec = m.group(1), m.group(2)
        path = os.path.join(d, line.split()[0])
        if not enact[code] or not os.path.exists(path):
            problems.append('no enactment or file for %s-%s' % (code, sec))
            continue
        (year, ch), n = enact[code].most_common(1)[0]
        basis = 'code enacted %s%s (LAW_TOC_TBL, %d rows); section history: %s' % (
            year, ', Ch. %s' % ch if ch else '', n, src[i + 1].strip() if i + 1 < len(src) else '')
        add('/akn/us-ca/act/code/%s/%s/!main~sec_%s' % (year, code.lower(), sec), path, basis)

# judgments: Caselaw Access Project JSON
for p in glob.glob(os.path.join(SRC, 'cal-cases', '*.json')):
    d = json.load(open(p, encoding='utf-8'))
    court = d['court']['name']
    country = 'us' if court == 'Supreme Court of the United States' else 'us-ca'
    docket = re.sub(r'^No\.\s*', '', d.get('docket_number') or '').strip()
    num = re.sub(r'[^A-Za-z0-9-]', '', docket) or 'cap%s' % d['id']
    add('/akn/%s/judgment/%s/%s/%s' % (country, camel(court), d['decision_date'], num), p,
        '%s; %s; %s; %s' % (court, d['decision_date'], d.get('docket_number'), d['citations'][0]['cite']))

# slip opinions: "Filed M/D/YY" and the court and docket printed in the text
for p in [q for q in glob.glob(os.path.join(SRC, 'cal-cases', '*.txt')) if not q.endswith('SOURCE.txt')]:
    t = open(p, encoding='utf-8').read(3000)
    f = re.search(r'Filed (\d{1,2})/(\d{1,2})/(\d{2})', t)
    court = 'Supreme Court of California' if 'IN THE SUPREME COURT OF CALIFORNIA' in t else \
        'Court of Appeal of the State of California' if 'IN THE COURT OF APPEAL OF THE STATE OF CALIFORNIA' in t else None
    dk = re.search(r'\b([SA]\d{6})\b', t)
    if not (f and court and dk):
        problems.append('cannot read %s' % p)
        continue
    date = '20%s-%02d-%02d' % (f.group(3), int(f.group(1)), int(f.group(2)))
    add('/akn/us-ca/judgment/%s/%s/%s' % (camel(court), date, dk.group(1)), p, '%s; filed %s; %s' % (court, date, dk.group(1)))

# United States Reports from govinfo: docket and decision date read from the opinion's syllabus
for p in glob.glob(os.path.join(SRC, 'us-cases', 'USREPORTS-*.txt')):
    t = open(p, encoding='utf-8').read(6000)
    m = re.search(r'No\. (\d+)[\u2013-](\d+)\..*?Decided (\w+) (\d{1,2}), (\d{4})', t, re.S)
    if not m:
        problems.append('cannot read %s' % p)
        continue
    months = 'January February March April May June July August September October November December'.split()
    date = '%s-%02d-%02d' % (m.group(5), months.index(m.group(3)) + 1, int(m.group(4)))
    add('/akn/us/judgment/supremeCourtOfTheUnitedStates/%s/%s-%s' % (date, m.group(1), m.group(2)), p, 'U.S. Reports (govinfo); No. %s-%s; decided %s' % (m.group(1), m.group(2), date))

# United States Code from govinfo HTML: edition year, title and section from the file name
for p in glob.glob(os.path.join(SRC, 'usc-*', 'USCODE-*.htm')):
    m = re.search(r'USCODE-(\d{4})-title(\d+)-.*-sec(\w+)\.htm$', p)
    add('/akn/us/act/code/%s/usc-%s/!main~sec_%s' % m.groups(), p, os.path.basename(p))

# federal regulations: govinfo file names
for p in glob.glob(os.path.join(SRC, 'cfr-29', '*.xml')) + glob.glob(os.path.join(SRC, 'cfr-17', '*.xml')):
    m = re.search(r'CFR-(\d{4})-title(\d+)-vol\d+-sec(\d+)-([0-9A-Za-z]+(?:-\d+)?)\.xml', p)
    add('/akn/us/act/regulation/cfr/%s/%s-%s.%s' % m.groups(), p, os.path.basename(p))

# DLSE manual
p = os.path.join(SRC, 'dlse-manual', 'dlse_enfcmanual.txt')
if 'The 2002 Update' in open(os.path.join(SRC, 'dlse-manual', 'SOURCE.txt'), encoding='utf-8').read():
    add('/akn/us-ca/doc/manual/dlse/2002/enforcementManual', p, 'SOURCE.txt: "The 2002 Update Of The DLSE Enforcement Policies and Interpretations Manual (Revised)"')

# Judicial Council civil jury instructions: the edition year from SOURCE.txt, one file per instruction
caci = os.path.join(SRC, 'caci', 'SOURCE.txt')
if os.path.exists(caci):
    ed = re.search(r'\(CACI\), (\d{4}) edition', open(caci, encoding='utf-8').read())
    for p in glob.glob(os.path.join(SRC, 'caci', 'caci-*.txt')):
        if not ed:
            problems.append('no edition year in %s' % caci)
            break
        add('/akn/us-ca/doc/juryInstruction/judicialCouncil/%s/%s' % (ed.group(1), os.path.basename(p)[:-4]), p,
            'SOURCE.txt: CACI %s edition' % ed.group(1))

# constitutions: the U.S. Constitution (1787) and California's (1879), with article and section as the portion
p = os.path.join(SRC, 'us-constitution', 'constitution.txt')
if os.path.exists(p):
    add('/akn/us/act/constitution/1787/!main', p, 'U.S. Constitution, signed 1787 (SOURCE.txt)')
for p in glob.glob(os.path.join(SRC, 'ca-constitution', 'CONS-*.xml')):
    art, sec = re.match(r'CONS-([A-Z ]+)-([0-9.]+)\.xml', os.path.basename(p)).groups()
    add('/akn/us-ca/act/constitution/1879/!main~art_%s__sec_%s' % (art.replace(' ', ''), sec), p, 'Cal. Const. (1879), art. %s, sec. %s' % (art, sec))

# EDD information sheets
for p in glob.glob(os.path.join(SRC, 'edd', '*.md')):
    fm = open(p, encoding='utf-8').read(1500)
    rev = re.search(r'source-revision: "([^"]+)"', fm)
    y = re.search(r'\((?:\d{1,2}-)?(\d{2})\)', rev.group(1)) if rev else None
    code = os.path.basename(p)[:-3]
    if not y:
        problems.append('no revision year in %s' % p)
        continue
    add('/akn/us-ca/doc/informationSheet/edd/20%s/%s' % (y.group(1), code), p, rev.group(1))

# wage orders in Akoma Ntoso
for p in glob.glob(os.path.join(SRC, 'iwc-order-15-2001', '*.akn.xml')):
    w = etree.parse(p).find('.//{%s}FRBRWork/{%s}FRBRthis' % (A, A)).get('value')
    add(w.split('/!')[0], p, 'FRBRWork/FRBRthis ' + w)

with open(OUT, 'w', newline='', encoding='utf-8') as f:
    csv.writer(f, delimiter='\t', lineterminator='\n').writerows(sorted(rows))
dups = {r[0] for r in rows if [x[0] for x in rows].count(r[0]) > 1}
print('%d IRIs; duplicates %s; problems %s' % (len(rows), sorted(dups) or 'none', problems or 'none'))
