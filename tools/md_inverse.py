"""Read Markdown back into CAML with cmarkgfm (Python bindings to GitHub's cmark-gfm), to test the mapping.

The Markdown is rendered to HTML as GitHub's parser renders it (raw HTML kept: CMARK_OPT_UNSAFE; GitHub's
sanitizer is not applied), and the HTML is mapped back to CAML by the inverse of tools/caml.lua and
tools/caml_html.raw_line:
  U+2002, U+2003 in text            -> the empty EnSpace, EmSpace spans
  <span>X</span>, X one of those    -> X as text (the text's own en space, em space or fraction slash)
  <sup>n</sup>U+2044<sub>d</sub>    -> caml:Fraction
  <em>, <strong>                    -> <i>, <b> (pandoc writes *...* and **...**)
  <a> in a section's text           -> its words (the links are generated; the source has none)
sections(text) reads a file written by tools/render_md.py into (LAW_SECTION_TBL id, caml:Content) pairs.
"""
import re

import cmarkgfm
from cmarkgfm.cmark import Options
from lxml import etree

from tools.caml_md import CAML, EM, EN, FRAC, KNOWN

NAMES = {n.lower(): (ns, n) for ns, n in KNOWN}
SPACES = {EN: 'EnSpace', EM: 'EmSpace'}


def render(markdown):
    """GitHub's HTML for the Markdown, parsed as XML inside a <root>."""
    out = cmarkgfm.github_flavored_markdown_to_html(markdown, options=Options.CMARK_OPT_UNSAFE)
    return etree.fromstring(('<root>%s</root>' % out).encode('utf-8'))


def _make(tag, attrib):
    if tag in ('em', 'strong'):
        tag = {'em': 'i', 'strong': 'b'}[tag]
    ns, n = NAMES[tag.lower()]
    return etree.Element('{%s}%s' % (ns, n) if ns else n, attrib)


def _put_text(parent, text):
    """Append text to parent, turning U+2002 and U+2003 into the spans they stand for."""
    for piece in re.split('([%s%s])' % (EN, EM), text or ''):
        if not piece:
            continue
        if piece in SPACES:
            parent.append(etree.Element('span', {'class': SPACES[piece]}))
        elif len(parent):
            parent[-1].tail = (parent[-1].tail or '') + piece
        else:
            parent.text = (parent.text or '') + piece


def _children(src, dst):
    _put_text(dst, src.text)
    kids = list(src)
    i = 0
    while i < len(kids):
        c = kids[i]
        if c.tag == 'span' and not c.attrib and len(c) == 0 and c.text in (EN, EM, FRAC):
            if len(dst):
                dst[-1].tail = (dst[-1].tail or '') + c.text
            else:
                dst.text = (dst.text or '') + c.text
            _put_text(dst, c.tail)
        elif c.tag == 'sup' and i + 1 < len(kids) and kids[i + 1].tag == 'sub' and c.tail == FRAC:
            f = etree.SubElement(dst, '{%s}Fraction' % CAML)
            etree.SubElement(f, '{%s}Numerator' % CAML).text = c.text
            etree.SubElement(f, '{%s}Denominator' % CAML).text = kids[i + 1].text
            _put_text(dst, kids[i + 1].tail)
            i += 1
        elif c.tag == 'a':
            sub = etree.Element('x')
            _children(c, sub)
            _put_text(dst, sub.text)
            for g in list(sub):
                dst.append(g)
            _put_text(dst, c.tail)
        else:
            e = _make(c.tag, dict(c.attrib))
            dst.append(e)
            _children(c, e)
            _put_text(dst, c.tail)
        i += 1


def content(blocks):
    root = etree.Element('{%s}Content' % CAML, nsmap={'caml': CAML})
    for b in blocks:
        e = _make(b.tag, dict(b.attrib))
        root.append(e)
        _children(b, e)
    return root


def read_body(lines):
    """One section's Markdown lines -> caml:Content."""
    return content(list(render('\n\n'.join(lines))))


def _strip_front_matter(text):
    if text.startswith('---\n'):
        return text[text.index('\n---\n', 4) + 5:]
    return text


def sections(text):
    out, body, current = [], None, None
    for e in render(_strip_front_matter(text)):
        if not isinstance(e.tag, str):
            continue
        if re.fullmatch('h[1-6]', e.tag):
            a = e.find('a')
            if a is not None and a.get('title'):
                current, body = a.get('title'), []
                continue
        if current is None:
            continue
        if e.tag == 'p' and e.get('class') == 'history':
            out.append((current, content(body)))
            current = None
            continue
        body.append(e)
    return out
