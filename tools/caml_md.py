"""A one-to-one mapping between a section's text in the Legislature's CAML markup and lines of Markdown.

to_md(content) gives one line per child of caml:Content; from_md(lines) gives the Content back. For every section,
canonical(from_md(to_md(x))) == canonical(x), where canonical is the C14N serialization of normalize(x):

  normalize: each run of spaces, tabs and line breaks in text becomes one space, and whitespace-only text directly
  inside Content (between paragraphs) is dropped. Nothing else changes. The section's file keeps the bytes this drops.

A line is one of two kinds:
  inline   a paragraph <p> with no attributes, written as Markdown text:
             text           ASCII punctuation that Markdown reads is escaped with a backslash; a paragraph's leading
                            or trailing space is written &#x20;
             EnSpace span   U+2002, EmSpace span U+2003 (an en or em space that is text is written &#x2002;, &#x2003;)
             Fraction       <sup>numerator</sup>U+2044<sub>denominator</sub> (U+2044 as text is written &#x2044;)
             other markup   the element's own tags, e.g. <i>...</i>, with the same rules inside
  raw      any other child (a paragraph with attributes, an empty paragraph, a table, a line break), or a paragraph
           whose inline form would itself read as one element: the element as XML on one line, with the same
           characters for EnSpace, EmSpace and Fraction. GitHub renders it as an HTML block.
A line is raw exactly when it reads as one XML element; the writer never writes an inline line that does.
Markup this table does not cover raises Unmapped, so nothing is converted by guess.
"""
import re

from lxml import etree

CAML = 'http://lc.ca.gov/legalservices/schemas/caml.1#'
EN, EM, FRAC = '\u2002', '\u2003', '\u2044'
KNOWN = {(None, n) for n in ('p', 'span', 'br', 'i', 'b', 'u', 'table', 'tbody', 'tr', 'td', 'colgroup', 'col', 'h1',
                            'LabelledField')} | {(CAML, n) for n in ('Fraction', 'Numerator', 'Denominator')}
VOID = {'br', 'col'}
ESCAPE = set('\\`*_[]<>#|~&$!')
WS = re.compile(r'[ \t\r\n]+')
WRAP = '<caml:Content xmlns:caml="%s">%%s</caml:Content>' % CAML


class Unmapped(ValueError):
    """Markup the mapping does not cover."""


def _name(e):
    q = etree.QName(e)
    if not isinstance(e.tag, str) or (q.namespace, q.localname) not in KNOWN:
        raise Unmapped('not in the mapping: %r' % (e.tag if isinstance(e.tag, str) else etree.tostring(e)))
    return ('caml:' if q.namespace == CAML else '') + q.localname


def normalize(content):
    x = etree.fromstring(etree.tostring(content))
    if (etree.QName(x).namespace, etree.QName(x).localname) != (CAML, 'Content'):
        raise Unmapped('the root is not caml:Content')
    for e in x.iter():
        if e is not x:
            _name(e)
        for attr in ('text', 'tail'):
            v = getattr(e, attr)
            if v is not None:
                setattr(e, attr, WS.sub(' ', v) or None)
    if x.text is not None and x.text.strip():
        raise Unmapped('text outside a paragraph')
    if x.text is not None and not x.text.strip():
        x.text = None
    for c in x:
        if c.tail is not None:
            if c.tail.strip():
                raise Unmapped('text outside a paragraph')
            c.tail = None
    return x


def canonical(content):
    return etree.tostring(normalize(content), method='c14n')


def _is_space(e, cls):
    return dict(e.attrib) == {'class': cls} and e.text is None and len(e) == 0


def _fraction(e):
    """(numerator, denominator) if e is a plain Fraction, else None."""
    if etree.QName(e).localname != 'Fraction' or e.attrib or e.text or len(e) != 2:
        return None
    n, d = e
    if [etree.QName(n).localname, etree.QName(d).localname] != ['Numerator', 'Denominator']:
        return None
    if n.attrib or d.attrib or len(n) or len(d) or n.tail or d.tail:
        return None
    return n.text or '', d.text or ''


def _attrs(e):
    return ''.join(' %s="%s"' % (k, v.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
                                 .replace('"', '&quot;')) for k, v in e.attrib.items())


def _content(e, text):
    """The content of e (its text and children with their tails), with text written by text()."""
    out = [text(e.text or '')]
    for c in e:
        if _name(c) == 'span' and _is_space(c, 'EnSpace'):
            out.append(EN)
        elif _name(c) == 'span' and _is_space(c, 'EmSpace'):
            out.append(EM)
        elif _fraction(c) is not None:
            n, d = _fraction(c)
            out.append('<sup>%s</sup>%s<sub>%s</sub>' % (text(n), FRAC, text(d)))
        elif _name(c) in ('sup', 'sub'):
            raise Unmapped('sup/sub would read as a Fraction')
        else:
            out.append(_element(c, text))
        out.append(text(c.tail or ''))
    return ''.join(out)


def _element(e, text):
    name = _name(e)
    inner = _content(e, text)
    if not inner and etree.QName(e).localname in VOID:
        return '<%s%s/>' % (name, _attrs(e))
    return '<%s%s>%s</%s>' % (name, _attrs(e), inner, name)


def _md_text(s):
    return ''.join('\\' + ch if ch in ESCAPE else '&#x%x;' % ord(ch) if ch in (EN, EM, FRAC) else ch for ch in s)


def _xml_text(s):
    return ''.join({'&': '&amp;', '<': '&lt;', '>': '&gt;'}.get(ch) or
                   ('&#x%x;' % ord(ch) if ch in (EN, EM, FRAC) else ch) for ch in s)


def _inline_line(p):
    s = _content(p, _md_text)
    if s.startswith(' '):
        s = '&#x20;' + s[1:]
    if s.endswith(' '):
        s = s[:-1] + '&#x20;'
    if s[:1] in ('-', '+', '='):
        s = '\\' + s
    m = re.match(r'(\d+)([.)])', s)
    if m:
        s = m.group(1) + '\\' + s[len(m.group(1)):]
    return s


def to_md(content):
    x = normalize(content)
    lines = []
    for c in x:
        line = None
        if _name(c) == 'p' and not c.attrib and (c.text or len(c)):
            line = _inline_line(c)
            if _raw(line) is not None:
                line = None
        if line is None:
            line = _element(c, _xml_text)
        lines.append(line)
    return lines


FRACTION_MD = re.compile('<sup>(.*?)</sup>%s<sub>(.*?)</sub>' % FRAC)


def _expand(s):
    s = s.replace(EN, '<span class="EnSpace"/>').replace(EM, '<span class="EmSpace"/>')
    return FRACTION_MD.sub(r'<caml:Fraction><caml:Numerator>\1</caml:Numerator>'
                           r'<caml:Denominator>\2</caml:Denominator></caml:Fraction>', s)


def _raw(line):
    """The element a raw line stands for, or None if the line is not one XML element."""
    if not line.startswith('<'):
        return None
    try:
        w = etree.fromstring((WRAP % _expand(line)).encode('utf-8'))
    except etree.XMLSyntaxError:
        return None
    if w.text or len(w) != 1 or w[0].tail:
        return None
    return w[0]


def _md_to_xml(line):
    out, i = [], 0
    while i < len(line):
        ch = line[i]
        if ch == '\\' and i + 1 < len(line):
            out.append(_xml_text(line[i + 1]))
            i += 2
        elif ch == '&':
            j = line.index(';', i)
            out.append(line[i:j + 1])
            i = j + 1
        elif ch == '<':
            j = line.index('>', i)
            out.append(line[i:j + 1])
            i = j + 1
        else:
            out.append(ch if ch in (EN, EM, FRAC) else _xml_text(ch))
            i += 1
    return ''.join(out)


def from_md(lines):
    root = etree.fromstring((WRAP % '').encode('utf-8'))
    for line in lines:
        e = _raw(line)
        if e is None:
            w = etree.fromstring((WRAP % ('<p>%s</p>' % _expand(_md_to_xml(line)))).encode('utf-8'))
            e = w[0]
        root.append(e)
    return root
