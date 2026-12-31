"""The registers of mappings/: read them, measure what they count, and write mappings/README.md from them.

usage: python3 -E -s -m tools.mappings            (writes mappings/README.md)
       python3 -E -s -m tools.mappings --measure  (prints each count as the data gives it)

tests/test_mappings.py compares the committed counts and page with what this module computes.
"""
import collections
import csv
import json
import os
import re
import sys

from lxml import etree

from tools import caml_md, pubinfo, render_md

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAPPINGS = os.path.join(ROOT, 'mappings')

LAYERS = {
    'enacted text': 'The words of the law: the text of each section, and section numbers.',
    'Legislature\'s data': 'What the Legislature\'s files say about the text: ids, order, places in the table of '
                           'contents, effective dates, history lines, and the markup of the section files.',
    'repository addition': 'What this repository writes: file and folder names, anchors, links, front matter, notices.',
    'undetermined': 'Not decided. Node headings are here: history lines record headings amended by statute, while '
                    'Labor Code section 6 says headings do not affect "the scope, meaning, or intent" of the '
                    'provisions.',
    'several': 'The step carries more than one layer.',
}
EQUALITIES = {
    'bytes': 'The same bytes.',
    'canonical XML': 'The same bytes after Canonical XML 1.0 (W3C Recommendation, 15 March 2001). Equal results mean '
                     'equivalent documents; different results do not prove that documents differ.',
    'normal form': 'Equal after this repository\'s whitespace rule (differences D02 and D03) and then Canonical XML 1.0.',
    'text': 'The same characters, read back from the Markdown after its escapes are undone.',
    'regenerated': 'The committed output equals a new run of the tool. This shows that the output is the tool\'s, not '
                   'that the tool is right.',
    'none': 'Not a comparison of two forms, or not tested.',
}
REVERSIBLE = {
    'yes': 'The input can be rebuilt from the output, up to the equality named.',
    'with the tables': 'Only together with the committed tables or lock.tsv.',
    'no': 'The output alone does not give the input back.',
    'n/a': 'A check or an addition, with nothing to reverse.',
}
KINDS = {
    'dropped': 'in the source, not in the output',
    'changed': 'written another way',
    'added': 'in the output, not in the source',
    'moved': 'in another place or grouping',
    'display': 'in the file, but not shown the same by a reader\'s program',
}


def read(name):
    with open(os.path.join(MAPPINGS, name), encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f, delimiter='\t', quoting=csv.QUOTE_NONE))


def lock(law_dir):
    with open(os.path.join(law_dir, 'lock.tsv'), encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f, delimiter='\t'))


def _sections(law_dir):
    for r in lock(law_dir):
        with open(os.path.join(law_dir, r['file']), 'rb') as f:
            data = f.read()
        yield r['law_section_id'], data, etree.fromstring(data)


def vocabulary(law_dir):
    """{'p': n, 'td@width': n, 'span@class=EnSpace': n, ...}: the number of sections that use each."""
    found = collections.Counter()
    for _, _, x in _sections(law_dir):
        items = set()
        for e in x.iterdescendants():
            n = caml_md.name(e)
            items.add(n)
            for k, v in e.attrib.items():
                items.add('%s@%s=%s' % (n, k, v) if k == 'class' else '%s@%s' % (n, k))
        found.update(items)
    return dict(found)


def _bodies(prototypes):
    """{law_section_id: the Markdown lines of its text} from the h1-node-heading files."""
    out = {}
    d = os.path.join(prototypes, 'h1-node-heading', 'LAB')
    for name in sorted(os.listdir(d)):
        if name == 'README.md':
            continue
        current = None
        with open(os.path.join(d, name), encoding='utf-8') as f:
            for line in f.read().split('\n'):
                m = re.match(r'#+ \[[^\]]+\]\(\S+ "([^"]+)"\) ', line)
                if m:
                    current = out.setdefault(m.group(1), [])
                elif line.startswith('<p class="history">'):
                    current = None
                elif current is not None and line:
                    current.append(line)
    return out


def measure(law_dir, prototypes):
    """{difference id: count}, each computed from the committed files."""
    n = collections.Counter()
    ids = set()
    link = re.compile(r'\[Section [^\]]*\]\[LAB [^\]]+\]')
    ws = ' \t\r\n'
    for i, data, x in _sections(law_dir):
        ids.add(i)
        texts = [t for e in x.iter() for t in (e.text, e.tail) if t]
        spans = {e.get('class') for e in x.iter('span')}
        n['D01'] += etree.tostring(x, method='c14n') != data
        n['D02'] += any(re.search(r'[\t\r\n]|  ', t) for t in texts)
        n['D03'] += any(''.join(b.itertext()) != ''.join(b.itertext()).strip(ws) for b in x)
        n['D04'] += bool(spans & {'EnSpace', 'EmSpace'})
        n['D05'] += any(c in t for t in texts for c in (caml_md.EN, caml_md.EM, caml_md.FRAC))
        n['D06'] += any(caml_md.local(e) == 'Fraction' for e in x.iterdescendants())
        n['D07'] += any(caml_md.local(e) in ('b', 'i') for e in x.iterdescendants())
        n['D08'] += any(not caml_md.is_inline(b) for b in caml_md.normalize(x))
        n['D09'] += any(p.find('.//h1') is not None for p in x.iter('p'))
        n['D10'] += any(e.get('class') for e in x.iterdescendants() if caml_md.local(e) != 'span') or \
            bool(spans & {'DottedLeaders', 'UnderlinedLeaders'})
        n['mentions'] += len(re.findall(r'Section \d', ''.join(''.join(b.itertext()) + '\n' for b in caml_md.normalize(x))))
    bodies = _bodies(prototypes)
    links = sum(len(link.findall(line)) for lines in bodies.values() for line in lines)
    n['D11'] = sum(any('\\' in line for line in lines) for lines in bodies.values())
    code = {r['code'] for r in lock(law_dir)}
    toc = [r for r in pubinfo.read_table(os.path.join(law_dir, 'LAW_TOC_TBL.dat'))
           if r[pubinfo.T_CODE] in code and r[pubinfo.T_ACTIVE] == 'Y']
    table = [r for r in pubinfo.read_table(os.path.join(law_dir, 'LAW_SECTION_TBL.dat')) if r[pubinfo.S_ID] in ids]
    n['D12'] = len(toc)
    n['D13'] = sum(r[pubinfo.T_HISTORY] != r[pubinfo.T_HISTORY].strip() for r in toc)
    n['D14'] = sum('  ' in r['history'] for r in lock(law_dir))
    n['D15'] = sum(r[pubinfo.S_SECTION] != pubinfo.section_number(r[pubinfo.S_SECTION]) + '.' for r in table)
    n['D16'] = len(ids)
    n['D17'] = len(table)
    numbers = collections.Counter((r[pubinfo.S_CODE], r[pubinfo.S_SECTION]) for r in table)
    n['D18'] = sum(numbers[(r[pubinfo.S_CODE], r[pubinfo.S_SECTION])] > 1 for r in table)
    n['D19'] = links
    n['D20'] = n.pop('mentions') - links
    n['D21'] = len(ids)
    n['D22'] = len(pubinfo.read_table(os.path.join(law_dir, 'CODES_TBL.dat')))
    return dict(n)


def _cell(s):
    return render_md._md(s)


def _table(head, rows):
    return ['| ' + ' | '.join(head) + ' |', '| ' + ' | '.join('---' for _ in head) + ' |'] + \
           ['| ' + ' | '.join(_cell(c) for c in r) + ' |' for r in rows] + ['']


def _tests(s):
    return s.replace(' ', ', ')


def page(mappings, differences, words):
    out = ['# Mappings of the law\'s files, and how the forms differ', '',
           'Generated by `tools/mappings.py` from [mappings.tsv](mappings.tsv), [differences.tsv](differences.tsv) and '
           '[vocabulary.tsv](vocabulary.tsv). Do not edit it by hand.', '',
           '## Scope', '',
           'This page describes how the section files in [src/law/us-ca](../src/law/us-ca/README.md) are copied from '
           'the Legislature\'s archive and converted to the Markdown files in `prototype/`. The counts are for the '
           'Labor Code, the only code committed so far. A difference that is not listed here is a defect.', '',
           'The law is the object language: this page and the registers are statements about its files, so they are '
           'kept outside its folder. Words of the law appear here only in quotation marks, with their source.', '',
           '## Layers', '',
           'Each mapping names the layer of what it writes.', '']
    out += _table(('Layer', 'Meaning'), LAYERS.items())
    out += ['## Kinds of equality', '', 'Two forms are only ever equal in a named sense.', '']
    out += _table(('Equality', 'Meaning'), EQUALITIES.items())
    out += ['## Reversible', '']
    out += _table(('Value', 'Meaning'), REVERSIBLE.items())
    out += ['## Mappings', '']
    out += _table(('Id', 'From', 'To', 'Tool', 'Defined by', 'Layer', 'Equality', 'Reversible', 'Tests'),
                  [(r['id'], r['from'], r['to'], r['tool'], r['defined_by'], r['layer'], r['equality'],
                    r['reversible'], _tests(r['test'])) for r in mappings])
    out += ['## Differences', '', 'Kinds: ' + '; '.join('%s, %s' % k for k in KINDS.items()) + '.', '']
    for r in differences:
        out += ['### %s: %s' % (r['id'], _cell(r['what'])), '',
                '- **Kind:** %s, in mapping %s' % (r['kind'], r['mapping']),
                '- **Count:** %s %s' % (r['count'], _cell(r['counted'])),
                '- **Why:** %s' % _cell(r['why']),
                '- **Could it be avoided?** %s' % _cell(r['avoidable']),
                '- **Where the original remains:** %s' % _cell(r['original']),
                '- **Author\'s decision:** %s' % _cell(r['decision']),
                '- **Tests:** %s' % _cell(_tests(r['test'])), '']
    out += ['## Vocabulary of the section files', '',
            'Every element, attribute and class used in the committed sections, and what becomes of it. '
            '`tools/caml_md.py` stops on any other.', '']
    out += _table(('Item', 'Becomes', 'Mapping', 'Sections'),
                  [(r['item'], r['becomes'], r['mapping'], r['sections']) for r in words])
    return '\n'.join(out).rstrip('\n') + '\n'


if __name__ == '__main__':
    if sys.argv[1:] == ['--measure']:
        law = os.path.join(ROOT, 'src', 'law', 'us-ca')
        print(json.dumps({'differences': measure(law, os.path.join(ROOT, 'prototype')),
                          'vocabulary': vocabulary(law)}, indent=1, sort_keys=True))
    elif sys.argv[1:]:
        raise SystemExit(__doc__)
    else:
        text = page(read('mappings.tsv'), read('differences.tsv'), read('vocabulary.tsv'))
        with open(os.path.join(MAPPINGS, 'README.md'), 'w', encoding='utf-8', newline='') as f:
            f.write(text)
