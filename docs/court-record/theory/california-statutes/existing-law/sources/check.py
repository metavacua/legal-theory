"""Check the converted sources in this folder against their standard. Python 3 standard library only.

    python3 docs/court-record/theory/california-statutes/existing-law/sources/check.py

Each converted file (*/*.md) must have:
  front matter     title, status: unofficial, publisher, source, source-revision, source-sha256, in that order;
                   the SHA-256 also listed in the folder's SOURCE.txt; the source on the publisher's own site
  title            one level-1 heading, equal to the front-matter title, right after the front matter
  notice           the "Unofficial text" notice, linking the source, right after the title
  sections         (orders) level-2 sections "N. TITLE", numbered 1, 2, 3 ... and ending with POSTING OF ORDER
  typography       in running text: no straight quotation marks or apostrophes, no U+2015/U+2016 quotation marks,
                   no ligature characters, no opening quotation mark printed as a closing one, no hyphen used as
                   a dash between words, a space after "Rev."
  no page matter   no running footer ("(INTERNET)", "Page 1 of 4", a lone "CU")
  corrections      every correction listed in the folder's SOURCE.txt ("... -> "[be aggregated]"") is in its file
                   (the State uses brackets itself, so brackets in the text can't all be corrections)
Headings and other Markdown structure are checked by markdownlint-cli2 with .markdownlint-cli2.jsonc.
Prints one line per problem and exits 1 if there are any.
"""
import glob, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
KEYS = ['title', 'status', 'publisher', 'source', 'source-revision', 'source-sha256']
HOSTS = {'Department of Industrial Relations': 'https://www.dir.ca.gov/',
         'Employment Development Department': 'https://edd.ca.gov/'}
NOTICE = ('> **Unofficial text.** Converted from the official PDF and revised for consistency; not an official '
          'publication of the State of California. The official text is at <%s>. Revisions are recorded in '
          '[`SOURCE.txt`](SOURCE.txt) and in this file’s history.')
PROTECT = re.compile(r'<[^>\n]*>|\]\([^)\n]*\)|https?://[^\s<>)\]]+|`[^`\n]*`')
TYPO = [(r'["\']', 'straight quotation mark or apostrophe'),
        (r'[―‖]', 'U+2015/U+2016 used as a quotation mark'),
        (r'[ﬀ-ﬆ]', 'ligature character'),
        (r'(?:^|(?<=[\s()\[]))”(?=[A-Za-z0-9])', 'opening quotation mark printed as a closing one'),
        (r'(?<=[A-Za-z0-9).,]) - (?=\S)', 'hyphen used as a dash between words'),
        (r'\bRev\.(?=\d)', 'no space after "Rev."')]
FOOTER = [(r'\((?:INTERNET|Internet)\)', 'running footer "(INTERNET)"'),
          (r'\bPage \d+ of \d+\b', 'running footer "Page n of m"'),
          (r'^\s*CU\s*$|\bCU (?=[A-Z])|"lbl"> *CU\b', 'running footer "CU"')]
LISTED = re.compile(r'^\s+(\S+\.md)\b.*?->\s*"(.+?)"(?:\s|$)', re.M)  # "  IWCArticle3.md, Section 7: "x" -> "y" ..."

problems = []
def bad(f, n, msg): problems.append('%s:%d: %s' % (os.path.relpath(f, HERE), n, msg))

for f in sorted(glob.glob(os.path.join(HERE, '*', '*.md'))):
    lines = open(f, encoding='utf-8').read().split('\n')
    folder = os.path.dirname(f)
    source_txt = open(os.path.join(folder, 'SOURCE.txt'), encoding='utf-8').read()
    # front matter
    if lines[0] != '---' or '---' not in lines[1:]:
        bad(f, 1, 'no front matter'); continue
    end = lines.index('---', 1)
    fm = {}
    for i, l in enumerate(lines[1:end], 2):
        m = re.fullmatch(r'([a-z0-9-]+): (.*)', l)
        if not m: bad(f, i, 'front matter line is not "key: value"'); continue
        fm[m.group(1)] = re.sub(r'^"(.*)"$', r'\1', m.group(2)).replace('\\"', '"')
    if list(fm) != KEYS: bad(f, 2, 'front matter keys %s, expected %s' % (list(fm), KEYS))
    if fm.get('status') != 'unofficial': bad(f, 2, 'status is not "unofficial"')
    pub = fm.get('publisher', '').replace(' (official PDF)', '')
    if not fm.get('source', '').startswith(HOSTS.get(pub, '\0')): bad(f, 2, 'source is not on the publisher’s site')
    sha = fm.get('source-sha256', '')
    if not re.fullmatch(r'[0-9a-f]{64}', sha) or sha not in source_txt: bad(f, 2, 'source-sha256 missing from SOURCE.txt')
    # title and notice
    rest = [(i + 1, l) for i, l in enumerate(lines) if i > end]
    body = [(n, l) for n, l in rest if l.strip()]
    if not body or body[0][1] != '# ' + fm.get('title', ''): bad(f, end + 2, 'first line is not "# " + the front-matter title')
    if len(body) < 2 or body[1][1] != NOTICE % fm.get('source', ''): bad(f, end + 4, 'the unofficial-text notice is missing or altered')
    h1 = [n for n, l in rest if l.startswith('# ')]
    if len(h1) != 1: bad(f, h1[1] if len(h1) > 1 else end + 2, 'more than one level-1 heading')
    # sections of an order
    if os.path.basename(f).startswith('IWCArticle'):
        secs = [(n, re.match(r'## (\d+)\. (.*)', l)) for n, l in rest if l.startswith('## ')]
        nums = [int(m.group(1)) if m else None for n, m in secs]
        if nums != list(range(1, len(nums) + 1)): bad(f, secs[0][0] if secs else 1, 'sections are not numbered 1, 2, 3 ...: %s' % nums)
        if not secs or not secs[-1][1] or not secs[-1][1].group(2).startswith('POSTING OF ORDER'):
            bad(f, secs[-1][0] if secs else 1, 'the last section is not POSTING OF ORDER')
    # running text
    for n, l in rest[2:]:
        text = PROTECT.sub(' ', l)
        for pat, msg in TYPO + FOOTER:
            if re.search(pat, text): bad(f, n, msg)
    tail = source_txt.split('Corrections of errors the State printed', 1)[-1]
    for name, fixed in LISTED.findall(tail):
        if name == os.path.basename(f) and fixed not in '\n'.join(lines).replace('*sic*', 'sic'):
            bad(f, 1, 'listed correction %r is not in the file' % fixed)

print('\n'.join(problems) if problems else 'check.py: %d files, no problems' % len(glob.glob(os.path.join(HERE, '*', '*.md'))))
sys.exit(1 if problems else 0)
