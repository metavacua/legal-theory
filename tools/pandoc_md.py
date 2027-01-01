"""Write sections of CAML as Markdown with pandoc (HTML reader, gfm writer) and tools/caml.lua.

Python only hands pandoc HTML it can read: each paragraph as it is, a Fraction as <span class="caml-fraction">
with <sup>/<sub>, a line break as <span class="caml-br"> (pandoc drops the spaces beside a <br/>), and each block Markdown cannot hold (tools/caml_html.raw_line) inside <pre class="caml-raw">,
which the filter writes back as raw HTML. pandoc does the Markdown: escaping, emphasis, line starts.
The pandoc version is pinned (PANDOC_VERSION): another version may escape differently, and the committed files
must be what this one writes.
"""
import html
import os
import subprocess

from tools import caml_html, caml_md

PANDOC_VERSION = '3.1.3'
FILTER = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'caml.lua')
MARK = '<!-- section %s -->'


class Failed(Exception):
    """A plain exception: SystemExit in a worker process would leave multiprocessing waiting for ever."""


def check_version():
    out = subprocess.run(['pandoc', '--version'], capture_output=True, text=True, check=True).stdout
    if out.split('\n')[0].split()[-1] != PANDOC_VERSION:
        raise Failed('pandoc %s is required; found: %s' % (PANDOC_VERSION, out.split('\n')[0]))


def pandoc(document):
    check_version()
    p = subprocess.run(['pandoc', '-f', 'html', '-t', 'gfm', '--wrap=none', '--lua-filter', FILTER],
                       input=document, capture_output=True, text=True)
    if p.returncode:
        raise Failed('pandoc failed: ' + p.stderr)
    return p.stdout


def esc(s):
    return html.escape(s, quote=False)


def raw(line):
    """A line pandoc is to write as it is."""
    return '<pre class="caml-raw">%s</pre>' % esc(line)


def inline_html(e):
    out = [esc(e.text or '')]
    for c in e:
        f = caml_md.fraction(c)
        if f is not None:
            out.append('<span class="caml-fraction"><sup>%s</sup><sub>%s</sub></span>' % (esc(f[0]), esc(f[1])))
        else:
            n = caml_md.name(c)
            inner = inline_html(c)
            if n == 'br':
                out.append('<span class="caml-br"></span>')
            elif n == 'caml:LabelledField':
                out.append('<span class="LabelledField">%s</span>' % inner)
            elif not inner and caml_md.local(c) in caml_html.VOID:
                out.append('<%s%s/>' % (n, caml_html.attrs(c)))
            else:
                out.append('<%s%s>%s</%s>' % (n, caml_html.attrs(c), inner, n))
        out.append(esc(c.tail or ''))
    return ''.join(out)


def blocks_html(content):
    """The HTML pandoc reads for one section's text."""
    x = caml_md.normalize(content)
    return ''.join('<p>%s</p>' % inline_html(b) if caml_md.is_inline(b) else raw(caml_html.raw_line(b)) for b in x)


def to_markdown(sections):
    """{key: caml:Content} -> {key: [Markdown lines, blank lines left out]}, with one pandoc run for all."""
    document = ''.join(raw(MARK % key) + blocks_html(c) for key, c in sections.items())
    out, key = {}, None
    for line in pandoc(document).split('\n'):
        if line.startswith('<!-- section ') and line.endswith(' -->'):
            key = line[len('<!-- section '):-len(' -->')]
            out[key] = []
        elif line:
            out[key].append(line)
    return out
