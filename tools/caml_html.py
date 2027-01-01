"""The raw-HTML form of the blocks Markdown cannot hold.

raw_line(block): a block that is not a plain paragraph (tools/caml_md.is_inline), as one line of XML/HTML:
  the EnSpace, EmSpace and ThinSpace spans as U+2002, U+2003 and U+2009; a Fraction as <sup>n</sup>U+2044<sub>d</sub>;
  those four characters, where they are the text's own, as <span>&#x2002;</span> and so on, the same convention
  tools/caml.lua uses inside paragraphs; a caml:LabelledField (a blank to fill in on a form) as
  <span class="LabelledField">; a caml:TipIn (pages of the printed statute that the archive leaves out) as
  <span class="TipIn" data-pages="N">, followed by a note in <ins>, the one addition made among the law's words.
"""
from tools import caml_md

VOID = {'br', 'col'}
LITERAL = set(caml_md.SPACES.values()) | {caml_md.FRAC}


def attrs(e):
    return ''.join(' %s="%s"' % (k, v.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
                                 .replace('"', '&quot;')) for k, v in e.attrib.items())


def _text(s):
    return ''.join({'&': '&amp;', '<': '&lt;', '>': '&gt;'}.get(ch) or
                   ('<span>&#x%x;</span>' % ord(ch) if ch in LITERAL else ch) for ch in s)


def _content(e):
    out = [_text(e.text or '')]
    for c in e:
        if caml_md.space(c):
            out.append(caml_md.space(c))
        elif caml_md.fraction(c) is not None:
            n, d = caml_md.fraction(c)
            out.append('<sup>%s</sup>%s<sub>%s</sub>' % (_text(n), caml_md.FRAC, _text(d)))
        else:
            out.append(raw_line(c))
        out.append(_text(c.tail or ''))
    return ''.join(out)


def raw_line(e):
    n = caml_md.name(e)
    inner = _content(e)
    if n == 'caml:LabelledField':
        return '<span class="LabelledField">%s</span>' % inner
    if n == 'caml:TipIn':
        pages = int(e.get('numPages'))
        return '<span class="TipIn" data-pages="%d">%s</span><ins>[%d page%s here in the printed statute, not in the ' \
               'Legislature\'s archive]</ins>' % (pages, inner, pages, 's' if pages > 1 else '')
    if not inner and caml_md.local(e) in VOID:
        return '<%s%s/>' % (n, attrs(e))
    return '<%s%s>%s</%s>' % (n, attrs(e), inner, n)
