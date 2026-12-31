"""The normal form of a section's CAML, its vocabulary, and the raw-HTML form of the blocks Markdown cannot hold.

normalize(content): each run of spaces, tabs and line breaks in text becomes one space; space at the start and end
  of each block (child of caml:Content) is dropped; whitespace-only text between blocks is dropped. Nothing else
  changes. The section's file keeps the bytes this drops.
  This is the repository's own rule, chosen so that each paragraph is one plain Markdown line. XML does not give
  it: XML passes all whitespace in content to the application, and Canonical XML keeps it. Markdown does not force
  it: numeric character references could carry the same characters.
canonical(content): normalize(content) serialized with Canonical XML 1.0 (lxml's method='c14n'). Two sections with
  equal results are equal up to the whitespace rule above; that is the equality the tests use.
An element outside KNOWN, an attribute outside KNOWN_ATTRS or a class outside KNOWN_CLASSES raises Unmapped, so nothing is converted by guess.

is_inline(block): a paragraph pandoc writes as Markdown (no attributes, not empty, no block inside it).
raw_line(block): any other block, as one line of XML/HTML: the EnSpace and EmSpace spans as U+2002 and U+2003,
  a Fraction as <sup>n</sup>U+2044<sub>d</sub>, and those three characters, where they are the text's own,
  as <span>&#x2002;</span> (&#x2003;, &#x2044;), the same convention tools/caml.lua uses inside paragraphs.
"""
import re

from lxml import etree

CAML = 'http://lc.ca.gov/legalservices/schemas/caml.1#'
EN, EM, FRAC = '\u2002', '\u2003', '\u2044'
# The elements found in the sections committed so far. Add one only with a test of its conversion.
KNOWN = {(None, n) for n in ('p', 'span', 'br', 'i', 'table', 'tbody', 'tr', 'td', 'colgroup', 'col', 'h1')} | {(CAML, n) for n in ('Fraction', 'Numerator', 'Denominator')}
# The attributes each element may carry, and the class values, as found in the sections committed so far.
KNOWN_ATTRS = {'p': {'class'}, 'span': {'class'}, 'col': {'width'},
               'table': {'border', 'class', 'frame', 'id', 'rules', 'width'},
               'td': {'align', 'colspan', 'valign', 'width'}}
KNOWN_CLASSES = {'p': {'Left10Point', 'Center10Point', 'Boundary10', 'Boundary00', 'Indent20', 'HangingIndent1'},
                 'span': {'EnSpace', 'EmSpace', 'DottedLeaders', 'UnderlinedLeaders'},
                 'table': {'convertedTable'}}
BLOCK = {'p', 'table', 'tbody', 'tr', 'td', 'colgroup', 'col', 'h1'}
VOID = {'br', 'col'}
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
    for v in [x.text] + [c.tail for c in x]:
        if v is not None and v.strip():
            raise Unmapped('text outside a paragraph')
    x.text = None
    for c in x:
        c.tail = None
        _strip_edges(c)
    return x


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


def is_space(e, cls):
    return local(e) == 'span' and dict(e.attrib) == {'class': cls} and e.text is None and len(e) == 0


def is_inline(block):
    return (name(block) == 'p' and not block.attrib and (block.text or len(block))
            and not any(local(d) in BLOCK for d in block.iterdescendants()))


def attrs(e):
    return ''.join(' %s="%s"' % (k, v.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
                                 .replace('"', '&quot;')) for k, v in e.attrib.items())


def _text(s):
    return ''.join({'&': '&amp;', '<': '&lt;', '>': '&gt;'}.get(ch) or
                   ('<span>&#x%x;</span>' % ord(ch) if ch in (EN, EM, FRAC) else ch) for ch in s)


def _content(e):
    out = [_text(e.text or '')]
    for c in e:
        if is_space(c, 'EnSpace'):
            out.append(EN)
        elif is_space(c, 'EmSpace'):
            out.append(EM)
        elif fraction(c) is not None:
            n, d = fraction(c)
            out.append('<sup>%s</sup>%s<sub>%s</sub>' % (_text(n), FRAC, _text(d)))
        else:
            out.append(raw_line(c))
        out.append(_text(c.tail or ''))
    return ''.join(out)


def raw_line(e):
    n = name(e)
    inner = _content(e)
    if not inner and local(e) in VOID:
        return '<%s%s/>' % (n, attrs(e))
    return '<%s%s>%s</%s>' % (n, attrs(e), inner, n)
