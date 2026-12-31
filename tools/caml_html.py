"""The raw-HTML form of the blocks Markdown cannot hold.

raw_line(block): a block that is not a plain paragraph (tools/caml_md.is_inline), as one line of
  XML/HTML: the EnSpace and EmSpace spans as U+2002 and U+2003, a Fraction as
  <sup>n</sup>U+2044<sub>d</sub>, and those three characters, where they are the text's own, as
  <span>&#x2002;</span> (&#x2003;, &#x2044;), the same convention tools/caml.lua uses inside paragraphs.
"""
from tools import caml_md

VOID = {'br', 'col'}


def attrs(e):
    return ''.join(' %s="%s"' % (k, v.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
                                 .replace('"', '&quot;')) for k, v in e.attrib.items())


def _text(s):
    return ''.join({'&': '&amp;', '<': '&lt;', '>': '&gt;'}.get(ch) or
                   ('<span>&#x%x;</span>' % ord(ch) if ch in (caml_md.EN, caml_md.EM, caml_md.FRAC) else ch) for ch in s)


def _content(e):
    out = [_text(e.text or '')]
    for c in e:
        if caml_md.is_space(c, 'EnSpace'):
            out.append(caml_md.EN)
        elif caml_md.is_space(c, 'EmSpace'):
            out.append(caml_md.EM)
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
    if not inner and caml_md.local(e) in VOID:
        return '<%s%s/>' % (n, attrs(e))
    return '<%s%s>%s</%s>' % (n, attrs(e), inner, n)
