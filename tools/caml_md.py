"""The normal form of a section's CAML, its vocabulary, and which blocks are plain paragraphs.

normalize(content): each run of spaces, tabs and line breaks in text becomes one space; space at the start and end
  of each block (child of caml:Content), numerator and denominator is dropped; whitespace-only text between blocks
  is dropped; text and inline markup standing directly in caml:Content (40 or so sections) are put in a paragraph;
  a namespace declaration nothing uses is dropped. Nothing else changes, and never a word.
  The section's file keeps what this drops.
  These are the repository's own rules, chosen so that each paragraph is one plain Markdown line. XML does not give
  them: XML passes all whitespace in content to the application, and Canonical XML keeps it. Markdown does not force
  them: numeric character references could carry the same characters.
canonical(content): normalize(content) serialized with Canonical XML 1.0 (lxml's method='c14n'). Two sections with
  equal results are equal up to the rules above; that is the equality the tests use.
An element outside KNOWN, an attribute outside KNOWN_ATTRS or a class outside KNOWN_CLASSES raises
Unmapped, so nothing is converted by guess.

is_inline(block): a paragraph pandoc writes as Markdown (no attributes, not empty, no block, missing page, or emphasis
that is empty or begins or ends with a space, inside it).
"""
import re

from lxml import etree

CAML = 'http://lc.ca.gov/legalservices/schemas/caml.1#'
FRAC = '\u2044'
# Empty spans that stand for a space, and the character written for each.
SPACES = {'EnSpace': '\u2002', 'EmSpace': '\u2003', 'ThinSpace': '\u2009'}
# The elements, attributes and classes found in the sections of pubinfo_2027.zip, all codes. Add one only with a test
# of its conversion.
KNOWN = {(None, n) for n in ('p', 'span', 'br', 'i', 'b', 'u', 'sub', 'sup', 'h1', 'table', 'colgroup', 'col', 'thead',
                             'tbody', 'tr', 'th', 'td')} | {
    (CAML, n) for n in ('Fraction', 'Numerator', 'Denominator', 'LabelledField', 'TipIn')}
KNOWN_ATTRS = {'p': {'class', 'style'}, 'span': {'class', 'style'}, 'col': {'width'}, 'caml:TipIn': {'numPages'},
               'table': {'align', 'border', 'class', 'frame', 'id', 'rules', 'style', 'width'},
               'tbody': {'style'}, 'tr': {'class', 'style'}, 'th': {'align', 'class', 'colspan', 'valign', 'width'},
               'td': {'align', 'class', 'colspan', 'height', 'rowspan', 'style', 'valign', 'width'}}
KNOWN_CLASSES = {
    'p': {'Boundary00', 'Boundary10', 'Boundary11', 'Boundary20', 'Center10Point', 'Center8Point', 'Centered',
          'FlushLeftRight', 'FlushRightFigure', 'HangingIndent', 'HangingIndent1', 'HangingIndent2', 'HangingIndent3',
          'HangingIndent4', 'HangingIndent5', 'HeaderCentered', 'HeaderJustify', 'HeaderLeft', 'HeaderRight', 'Indent20',
          'Justify10Point', 'Justify9Point', 'Left10Point', 'Normal', 'Outline1', 'Right10Point', 'Stub', 'Stub1'},
    'span': {'DashedLeaders', 'DottedLeaders', 'EmSpace', 'EnSpace', 'NbSpace', 'SmallCaps', 'SpacedLeaders',
             'SpecialFormatting', 'ThinSpace', 'UnderlinedLeaders'},
    'table': {'SGN', 'SIGV', 'convertedTable'},
    'td': {'Center10Point', 'HangingIndent', 'HangingIndent2', 'Justify10Point', 'Justify9Point', 'Left10Point',
           'Normal', 'Right10Point'},
    'th': {'Centered'}, 'tr': {'Center8Point', 'HangingIndent1'}}
BLOCK = {'p', 'table', 'thead', 'tbody', 'tr', 'th', 'td', 'colgroup', 'col', 'h1'}
EMPHASIS = {'i', 'b', 'u', 'sub', 'sup'}
WS = re.compile(r'[ \t\r\n]+')


class Unmapped(ValueError):
    """Markup the mapping does not cover."""


def local(e):
    return etree.QName(e).localname


def name(e):
    if not isinstance(e.tag, str):
        raise Unmapped('not in the mapping: %r' % etree.tostring(e))
    q = etree.QName(e)
    if (q.namespace, q.localname) not in KNOWN:
        raise Unmapped('not in the mapping: %r' % e.tag)
    return ('caml:' if q.namespace == CAML else '') + q.localname


def check_attributes(e):
    n = name(e)
    for k, v in e.attrib.items():
        if k not in KNOWN_ATTRS.get(n, ()) or (k == 'class' and v not in KNOWN_CLASSES[n]):
            raise Unmapped('not in the mapping: %s %s="%s"' % (n, k, v))


def _strip_edges(block):
    """Drop space at the start of the block's first text and the end of its last text, in document order."""
    e = block
    while e.text is None and len(e):
        e = e[0]
    if e.text is not None:
        e.text = e.text.lstrip(' ') or None
    e = block
    while True:
        if len(e) == 0:
            if e.text is not None:
                e.text = e.text.rstrip(' ') or None
            break
        if e[-1].tail is not None:
            e[-1].tail = e[-1].tail.rstrip(' ') or None
            break
        e = e[-1]


def normalize(content):
    x = etree.fromstring(etree.tostring(content))
    if (etree.QName(x).namespace, etree.QName(x).localname) != (CAML, 'Content'):
        raise Unmapped('the root is not caml:Content')
    for e in x.iter():
        if e is not x:
            check_attributes(e)
        for attr in ('text', 'tail'):
            v = getattr(e, attr)
            if v is not None:
                setattr(e, attr, WS.sub(' ', v) or None)
        if local(e) in ('Numerator', 'Denominator'):
            _strip_edges(e)
    _wrap_loose(x)
    for c in x:
        _strip_edges(c)
    etree.cleanup_namespaces(x, keep_ns_prefixes=['caml'])
    return x


def _wrap_loose(x):
    """Put each run of text and inline elements standing directly in caml:Content in a <p>."""
    children, text = list(x), x.text
    x.text = None
    run = None

    def add_text(t):
        nonlocal run
        if not (t or '').strip(' ') and run is None:
            return
        if run is None:
            run = etree.Element('p')
        if len(run):
            run[-1].tail = (run[-1].tail or '') + (t or '') or None
        else:
            run.text = (run.text or '') + (t or '') or None
    for c in children:
        x.remove(c)
    out = []
    add_text(text)
    for c in children:
        tail, c.tail = c.tail, None
        if local(c) in BLOCK or (local(c) == 'br' and run is None):
            if run is not None:
                out.append(run)
                run = None
            out.append(c)
        else:
            if run is None:
                run = etree.Element('p')
            run.append(c)
        add_text(tail)
    if run is not None:
        out.append(run)
    x.extend(out)


def canonical(content):
    return etree.tostring(normalize(content), method='c14n')


def fraction(e):
    """(numerator, denominator) if e is a plain Fraction, else None."""
    if local(e) != 'Fraction' or e.attrib or e.text or len(e) != 2:
        return None
    n, d = e
    if [local(n), local(d)] != ['Numerator', 'Denominator'] or n.attrib or d.attrib or len(n) or len(d) \
            or n.tail or d.tail:
        return None
    return n.text or '', d.text or ''


def space(e):
    """The character written for e if it is an empty span that stands for a space, else None."""
    if local(e) == 'span' and list(e.attrib) == ['class'] and e.text is None and len(e) == 0:
        return SPACES.get(e.get('class'))


def _plain_emphasis(e):
    """Emphasis that *...* can hold: some text, and no space just inside its ends, which pandoc would move out."""
    text = ''.join(e.itertext())
    return bool(text.strip()) and text == text.strip(' ')


def is_inline(block):
    return (name(block) == 'p' and not block.attrib and (block.text or len(block))
            and not any(local(d) in BLOCK or local(d) == 'TipIn' or (local(d) in EMPHASIS and not _plain_emphasis(d))
                        for d in block.iterdescendants()))
