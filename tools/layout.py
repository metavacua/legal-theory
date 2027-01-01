"""Where each part of the law goes in the Markdown tree, from the Legislature's tables and lock.tsv alone.

The tree follows LAW_TOC_TBL: folders carry the levels above a file, headings the file's own level and those below.
  <CODE>/README.md                       the code: its table of contents
  <CODE>/<top node>/README.md            every top-level node (division, title, part or article) is a folder
  <CODE>/<top node>/<node>.md            each node below it is a file holding everything under it, unless
  <CODE>/<top node>/<node>/README.md     its section files together pass SPLIT bytes: then it is a folder too
A folder's README.md holds the node's own sections, if any, and links to its parts.

Names: the kind and number in the heading, "PART 2.8. CIVIL RIGHTS DEPARTMENT" -> part-2.8; a heading without a
number -> its words. Nodes of one parent that would share a name get "-from-<first section>" added, all of them, with the section's version if that is needed.
Nothing here depends on the rendered text, so an address changes only if the Legislature's table does or a node
passes SPLIT.
"""
import csv
import os
import posixpath
import re
from dataclasses import dataclass, field

from tools import pubinfo

SPLIT = 750_000  # bytes of section files; the Markdown is up to a third larger, and GitHub recommends 1 MB at most
KINDS = 'division|title|part|chapter|subchapter|article'


@dataclass
class Section:
    id: str
    code: str
    stem: str      # the file name without .xml: 515.5, 1156~202374, XIII_A-1
    number: str    # lock.tsv's section: 515.5, 1156, XIII_A-1
    title: str     # the section number as LAW_SECTION_TBL prints it: "515.5.", "[671.]", "SEC. 3."
    file: str      # relative to the law's folder
    history: str
    size: int
    node: 'Node' = None


@dataclass
class Node:
    code: str
    path: str      # NODE_TREEPATH
    level: int
    heading: str
    history: str
    parent: 'Node' = None
    children: list = field(default_factory=list)
    sections: list = field(default_factory=list)
    name: str = ''
    size: int = 0
    page: str = ''         # the Markdown file it is on
    owns_page: bool = False

    def line(self):
        return (self.parent.line() if self.parent else []) + [self]

    @property
    def anchor(self):
        return 'toc-' + '-'.join(n.name for n in self.line())

    @property
    def is_folder(self):
        return self.owns_page and self.page.endswith('/README.md')


@dataclass
class Law:
    folder: str
    codes: dict            # {code: name}, every code of CODES_TBL
    tops: dict             # {code: [top nodes]}, the codes in lock.tsv
    nodes: dict            # {code: [all nodes in the table's order]}
    sections: dict         # {LAW_SECTION_TBL id: Section}
    numbers: dict          # {(code, number): [Section]}


def words(s, most=50):
    s = re.sub(r'[^a-z0-9]+', '-', s.lower()).strip('-')
    return s if len(s) <= most else s[:most + 1].rsplit('-', 1)[0]


def node_name(heading):
    m = re.match(r'\[?(%s) (\d+(?:\.\d+)*[a-z]?|[ivxl]+(?: [a-d])?)(?=[.\s])' % KINDS, heading.lower())
    if m:
        return '%s-%s' % (m.group(1), m.group(2).replace(' ', '-'))
    return words(heading.split(':')[0]) if heading.startswith('PREAMBLE:') else words(re.sub(r'\[[^\]]*\]\s*$', '', heading))


def _name_children(nodes):
    count = {}
    for n in nodes:
        n.name = node_name(n.heading)
        count[n.name] = count.get(n.name, 0) + 1
    same = [n for n in nodes if count[n.name] > 1]
    for add in (lambda s: s.number, lambda s: s.stem):  # the stem tells two versions of one section apart
        new = {id(n): n.name + ('-from-' + add(_first_section(n)) if _first_section(n)
                                else '-' + words(n.heading.split('. ', 1)[-1])) for n in same}
        if len(set(new.values())) == len(same):
            break
    for n in same:
        n.name = new[id(n)]
    if len({n.name for n in nodes}) != len(nodes) or not all(n.name for n in nodes):
        raise SystemExit('two nodes would share a name: %s' % sorted(n.name for n in nodes))


def _first_section(n):
    if n.sections:
        return n.sections[0]
    return next(filter(None, map(_first_section, n.children)), None)


def _place(n, folder):
    """folder: where n's own file or folder goes."""
    if n.parent is None or (n.children and n.size > SPLIT):
        n.owns_page, n.page = True, posixpath.join(folder, n.name, 'README.md')
        for c in n.children:
            _place(c, posixpath.join(folder, n.name))
    else:
        n.owns_page, n.page = True, posixpath.join(folder, n.name + '.md')
        _inherit(n)


def _inherit(n):
    for c in n.children:
        c.page = n.page
        _inherit(c)


def load(law_dir):
    codes = {code: name.rsplit(' - ', 1)[0].lstrip('* ')
             for code, name in pubinfo.read_table(os.path.join(law_dir, 'CODES_TBL.dat'))}
    with open(os.path.join(law_dir, 'lock.tsv'), encoding='utf-8', newline='') as f:
        lock = {r['law_section_id']: r for r in csv.DictReader(f, delimiter='\t')}
    here = {r['code'] for r in lock.values()}
    sections, numbers, by_version = {}, {}, {}
    for r in pubinfo.read_table(os.path.join(law_dir, 'LAW_SECTION_TBL.dat')):
        row = lock.get(r[pubinfo.S_ID])
        if row:
            s = Section(r[pubinfo.S_ID], row['code'], os.path.basename(row['file'])[:-len('.xml')], row['section'],
                        r[pubinfo.S_SECTION], row['file'], row['history'],
                        os.path.getsize(os.path.join(law_dir, row['file'])))
            sections[s.id] = s
            numbers.setdefault((s.code, s.number), []).append(s)
            by_version[s.code, r[pubinfo.S_VERSION_ID]] = s
    if set(sections) != set(lock) or len(by_version) != len(sections):
        raise SystemExit('lock.tsv and LAW_SECTION_TBL do not name the same sections')
    nodes, by_path = {c: [] for c in sorted(here)}, {}
    for r in sorted((r for r in pubinfo.read_table(os.path.join(law_dir, 'LAW_TOC_TBL.dat'))
                     if r[pubinfo.T_CODE] in here and r[pubinfo.T_ACTIVE] == 'Y'),
                    key=lambda r: int(r[pubinfo.T_SEQUENCE])):
        history = r[pubinfo.T_HISTORY].strip()
        path = r[pubinfo.T_TREEPATH]
        n = Node(r[pubinfo.T_CODE], path, int(r[pubinfo.T_LEVEL]), r[pubinfo.T_HEADING],
                 '' if history == 'NULL' else history)
        by_path[n.code, path] = n
        nodes[n.code].append(n)
        if '.' in path:
            n.parent = by_path[n.code, path.rsplit('.', 1)[0]]
            n.parent.children.append(n)
    # Joined by version id: the table gives one section's own id with a stray space (WAT 31142.39).
    for r in sorted((r for r in pubinfo.read_table(os.path.join(law_dir, 'LAW_TOC_SECTIONS_TBL.dat'))
                     if r[pubinfo.TS_CODE] in here), key=lambda r: (int(r[pubinfo.TS_SEQUENCE]), r[pubinfo.TS_ID])):
        s = by_version.get((r[pubinfo.TS_CODE], r[pubinfo.TS_VERSION_ID]))
        if s is None or s.node is not None:
            raise SystemExit('LAW_TOC_SECTIONS_TBL places an unknown section, or one twice: ' + r[pubinfo.TS_ID])
        s.node = by_path[s.code, r[pubinfo.TS_TREEPATH]]
        s.node.sections.append(s)
        for n in s.node.line():
            n.size += s.size
    lost = [s.id for s in sections.values() if s.node is None]
    if lost:
        raise SystemExit('sections without a place in LAW_TOC_SECTIONS_TBL: %s' % lost[:5])
    tops = {}
    for code, all_nodes in nodes.items():
        tops[code] = [n for n in all_nodes if n.parent is None]
        _name_children(tops[code])
        for n in all_nodes:
            _name_children(n.children)
        for n in tops[code]:
            _place(n, code)
    return Law(law_dir, codes, tops, nodes, sections, numbers)
