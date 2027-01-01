"""The place of each subdivision label, such as (h)(1)(A), in its section.

The Legislature's markup has no element for a subdivision: a label is plain text at the start of a paragraph. This
reads the labels of a section as one sequence, finds every complete reading that the usual order allows, and gives a
label a path only if all those readings agree. Otherwise it refuses, and says why. The paths are this repository's
reading, not the Legislature's data.

Order: (a) (1) (A) (i) (I), then (ia)(Ia) or (aa). A label either opens a list under the current item, with that
list's first value, or is the exact successor of an item above it. A second label in the same paragraph start, as in
(a)(1), only opens a list. After z comes aa; after aa, ab or bb. If the usual order has no reading, lists may also open
at another level, as in the Commercial Code's (1)(a); still only complete readings count.
Refused: labels that begin inside an open quotation; sections with no complete reading; labels with two readings; a
list that opens after an unlabelled paragraph that follows the item above it, since it may belong to that paragraph.

place(content) -> [Label(block, position, text, path, reason)] in order; block is the index of the child of the
normalized caml:Content whose start the label stands at, or None if it stands later in that child.
"""
import collections
import re

from tools import caml_md

Label = collections.namedtuple('Label', 'block position text path reason')
ONE = r'\(\s*(?:[A-Za-z]{1,5}(?:[.-]\d+)?|\d{1,3}(?:\.\d+)?)\s*\)'
RUN = re.compile(r'\s*((?:' + ONE + r'[ \t\r\n\u2002\u2003\u2009\u00a0]*)+)')
LABEL = re.compile(r'\(\s*([^)\s]*)\s*\)')
LETTER, NUMBER, CAPITAL, ROMAN, CAPITAL_ROMAN, MIXED, CAPITAL_MIXED, DOUBLE = range(8)
FIRST = {LETTER: 'a', NUMBER: '1', CAPITAL: 'A', ROMAN: 'i', CAPITAL_ROMAN: 'I', MIXED: 'ia', CAPITAL_MIXED: 'Ia',
         DOUBLE: 'aa'}
USUAL = {None: (LETTER, NUMBER, CAPITAL), LETTER: (NUMBER,), NUMBER: (CAPITAL,), CAPITAL: (ROMAN,),
         ROMAN: (CAPITAL_ROMAN,), CAPITAL_ROMAN: (MIXED, DOUBLE), MIXED: (CAPITAL_MIXED,), CAPITAL_MIXED: (), DOUBLE: ()}
ANY = {None: tuple(range(8)), **{t: tuple(u for u in range(8) if u != t) for t in range(8)}}


def _roman(n):
    out = ''
    for value, letters in ((50, 'l'), (40, 'xl'), (10, 'x'), (9, 'ix'), (5, 'v'), (4, 'iv'), (1, 'i')):
        while n >= value:
            out += letters
            n -= value
    return out


NEXT_ROMAN = {_roman(n): _roman(n + 1) for n in range(1, 79)}


def _next_letters(s):
    if len(s) == 1:
        return {chr(ord(s) + 1)} if s != 'z' else {'aa'}
    out = set()
    if len(set(s)) == 1:
        out.add(chr(ord(s[0]) + 1) * len(s) if s[0] != 'z' else 'a' * (len(s) + 1))
    if len(s) == 2:
        out.add(s[0] + chr(ord(s[1]) + 1) if s[1] != 'z' else chr(ord(s[0]) + 1) + 'a')
    return out


def _successors(kind, s):
    if kind in (LETTER, DOUBLE):
        return _next_letters(s)
    if kind == NUMBER:
        return {str(int(s) + 1)}
    if kind == CAPITAL:
        return {q.upper() for q in _next_letters(s.lower())}
    if kind == ROMAN:
        return {NEXT_ROMAN.get(s)}
    if kind == CAPITAL_ROMAN:
        return {(NEXT_ROMAN.get(s.lower()) or '').upper()}
    return {s[0] + chr(ord(s[1]) + 1)}


def _step(stack, s, nested, opens):
    """Every stack the label s can lead to; nested: it follows another label in the same paragraph start."""
    out = []
    on = {t for t, _ in stack}
    for t in opens[stack[-1][0] if stack else None]:
        if FIRST[t] == s and t not in on:
            out.append(stack + ((t, s),))
    if not nested:
        for i, (t, q) in enumerate(stack):
            if s in _successors(t, q):
                out.append(stack[:i] + ((t, s),))
    return out


def _readings(labels, opens):
    """For each label the set of its paths over all complete readings, or None if there is no complete reading."""
    layers = [{(): None}]
    for _, position, s in labels:
        after = {}
        for stack in layers[-1]:
            for new in _step(stack, s, position > 0, opens):
                after.setdefault(new, set()).add(stack)
        if not after:
            return None
        layers.append(after)
    keep, out = set(layers[-1]), []
    for layer in reversed(layers[1:]):
        out.append({tuple(q for _, q in stack) for stack in keep})
        keep = set().union(*(layer[stack] for stack in keep))
    return out[::-1]


def _paragraphs(content):
    """[(text or None for a table, child index, True if it is the start of that child)]: a nested paragraph, heading,
    table or line break ends the paragraph before it."""
    out, buffer, state = [], [], [0, True]

    def end():
        text = ''.join(buffer)
        buffer.clear()
        if text.strip():
            out.append((text, state[0], state[1]))
            state[1] = False

    def walk(e):
        n = caml_md.local(e)
        if n == 'table':
            end()
            out.append((None, state[0], False))
            state[1] = False
            return
        if n == 'br':
            end()
            return
        if n in ('p', 'h1'):
            end()
        if n == 'span':
            buffer.append(caml_md.space(e) or '')
        buffer.append(e.text or '')
        for c in e:
            walk(c)
            buffer.append(c.tail or '')
        if n in ('p', 'h1'):
            end()
    for index, child in enumerate(content):
        state[:] = [index, True]
        walk(child)
        end()
    return out


def place(content):
    found, where, quoted, open_quote = [], [], set(), False
    for n, (text, child, start) in enumerate(_paragraphs(caml_md.normalize(content))):
        if text is None:
            continue
        if open_quote:
            quoted.add(n)
        marks = re.findall('[\u201c\u201d]', text)
        if marks:
            open_quote = marks[-1] == '\u201c'
        m = RUN.match(text.replace('\u206d', ''))
        for position, s in enumerate(LABEL.findall(m.group(1)) if m else ()):
            found.append((n, position, s))
            where.append(child if start else None)
    result = ['quoted' if n in quoted else None for n, _, _ in found]
    use = [i for i, r in enumerate(result) if r is None]
    paths = None
    for opens in (USUAL, ANY):
        without = _readings([found[i] for i in use], opens)
        whole = _readings(found, opens) if len(use) < len(found) else without
        whole = whole and [whole[i] for i in use]
        if without or whole:
            paths = [a | b for a, b in zip(without or whole, whole or without)]
            break
    if paths is None:
        for i in use:
            result[i] = 'no reading'
    else:
        bar = before = None
        for j, i in enumerate(use):
            if len(paths[j]) > 1:
                result[i], before = 'ambiguous', None
                continue
            path = next(iter(paths[j]))
            if bar and not (len(path) > len(bar) and path[:len(bar)] == bar):
                bar = None
            if (not bar and before and found[i][1] == 0 and len(path) > len(before) >= (2 if opens is USUAL else 1)
                    and found[i][0] - found[use[j - 1]][0] > 1):
                bar = before
            result[i] = 'list after an unlabelled paragraph' if bar else path
            before = path
    return [Label(where[i], position, s, r if isinstance(r, tuple) else None, None if isinstance(r, tuple) else r)
            for i, ((_, position, s), r) in enumerate(zip(found, result))]
