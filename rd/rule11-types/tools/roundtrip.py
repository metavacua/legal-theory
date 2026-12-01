"""Content preservation between the repository's original certification and the Akoma Ntoso that AknRenderer regenerates from the typed objects.

Usage: python3 -I roundtrip.py [--expected TABLE | --write-expected TABLE] <original.akn.xml> <regenerated.akn.xml>

The two files lay a paragraph out differently. In the original a paragraph's content is one p: the contention, then ' Warrant: ...' (a legal contention)
or ' Source: ...' (a factual contention). In the regenerated file it is one p for each sentence of the paragraph: the contention first, then one p for each
warrant ('Warranted by: ...') and for the existing law an argument builds on ('Existing law: ...'), or the sentences that state the support ('Evidentiary
support: ...', 'Specifically so identified: ...'). So the files are compared by content, not by layout.

PAIRING. A paragraph of the original that has a @class (legal-contention, factual-contention, likely-evidentiary-support) is paired with the paragraph of
the regenerated file that has the same id: the @eId of the original's paragraph, and the @GUID of the regenerated file's (its eId is made from the place of the
paragraph by the Naming Convention, and the GUID is the id of the node that the database and the original know it by). A paragraph of the original with no @class (the purpose of (b)(1), the statement of no denials of (b)(4)) has
an id that the typed model fixes (b_1_1, b_4_none), so it is paired by position: with the paragraph in the same ordinal place of the section that has the
same num, '(b)(1)' or '(b)(4)'. A classed paragraph of the original that has no pair is MISSING; a paragraph of the regenerated file that is nobody's pair
is EXTRA; both are differences.

WHAT MUST BE THE SAME, for each pair (a difference in any makes the exit status 1):
  text      the contention's text, which must be IDENTICAL after white space is collapsed. In the original it is the text of the first p before its last
            ' Warrant:' (legal) or ' Source:' (factual, identified), whichever the paragraph's class has; for an unclassed paragraph, the text of the p. In the
            regenerated file it is the text of the first p. (Several p of an unclassed paragraph are compared one to one.)
  num, heading   the text of num and of heading of a classed paragraph, which must be IDENTICAL (both absent counts as identical).
  class, refersTo   which must be IDENTICAL where the original has one.
  warrant   for a legal contention only: the CONTENT WORDS of the warrant. In the original, the words after ' Warrant:'. In the regenerated file, the words of
            the p that start with 'Warranted by' (without that label), taken together. Words are lower-cased runs of letters and digits; a passage in
            parentheses (the citation of an authority) is left out on both sides, and so are the function words of FUNCTION_WORDS (articles, conjunctions,
            prepositions): the original joins two warrants with ', and ' and the regenerated file does not. The two must have the SAME words, the same number
            of times, in any order. The p that start with 'Existing law:' (the authorities an argument builds on) are not warrants and are not compared; a p of
            a legal contention that is neither the contention, a warrant nor existing law is a difference.
  evidence  for a factual contention or one that will likely have support: the refs the original has after ' Source:'. Every one of them must be a ref in
            the regenerated paragraph's sentences after the first, that names the same thing: an href is a name for a file only from the directory of the file
            that holds it, so a relative href is compared as the path that it makes from its own file's directory (the original's 'evidence/e.md', beside the
            matter's files, and the regenerated file's '../../../docs/court-record/matters/m/evidence/e.md', in generated/, are one file), and an href that is a
            URI, a path from the root of a server or a fragment as it is. (The regenerated file may carry more.)
  title     the docTitle of the preface.

WHAT IS EXPECTED TO DIFFER, and is compared against a table (--expected TABLE, one row of four tab-separated fields on a line: the scope, the aspect, what the original
has and what the regenerated file has; # begins a comment). The differences below are found and listed; a difference that is not in the table is NEW, a row of the table
that is not found is GONE, and each makes the exit status 1, so a difference that is not known fails the run. --write-expected TABLE writes the table from what is found
(to be read, and kept, as the statement of what the regenerated paper does not say as the original does):
  preface        each paragraph of the preface that is not the same text: the proponent and the date (the regenerated file ends the sentence with a full stop), the
                 category and the court (which the regenerated file has and the original does not), and the matter.
  structure      the parts, sections, subsections and block containers: their headings, where the numeral is the same (the regenerated file has the words of the rule),
                 and those that are only in one file.
  evidence       the text that states the support of a factual contention: the original's ' Source: ...' and the regenerated file's sentences after the first.
  derivation     each query of the original (a block named sql) that is not, verbatim, in the regenerated paragraph (in one of its p, or in one of its blocks).
  inline ref     each ref inside the text of a contention, which the typed model does not carry (the text is: the words of it are compared above, and not the link).
  paragraph number   the number of a paragraph that the original has and the regenerated file does not ((b)(1) and (b)(4): the typed paragraph has none).
Without a table, every one of these is NEW.

WHAT THE COMPARISON CANNOT FIND. A warrant is compared as a multiset of content words, so a change that only reorders its words, or only changes a function
word (of for to), is not found; and a warrant whose words are moved between two of the same contention's sentences is not either. The metadata block is not compared
(the regenerated file carries the original's classification and references, and derives its identification). Everything else about a contention's text is compared exactly.

The last line is a summary. Exit status: 0 if there is no difference, 1 if there is one, 2 if the files cannot be read.
"""
import os
import re
import sys
from collections import Counter
from urllib.parse import unquote

from lxml import etree

NS = {"a": "http://docs.oasis-open.org/legaldocml/ns/akn/3.0"}
REF = "{%s}ref" % NS["a"]
LEGAL, FACTUAL, ANTICIPATED = "legal-contention", "factual-contention", "likely-evidentiary-support"
MARKER = {LEGAL: " Warrant:", FACTUAL: " Source:", ANTICIPATED: " Source:"}
UNCLASSED_SECTIONS = {"(b)(1)", "(b)(4)"}

#: Words that carry no content of a warrant. The original joins its two warrants with ', and '; the regenerated file puts each in a p of its own.
FUNCTION_WORDS = frozenset(
    "a an the and or but nor so as of to for in on at by with from into than that this these those such it its is are be been was were".split())


SCHEME = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")


def names(href, directory):
    """What an href names, from the directory of the file that holds it: a URI, a path from the root of a server and a fragment as they are, any other as the path that it makes."""
    if SCHEME.match(href) or href.startswith("#") or href.startswith("/"):
        return href
    path, rest = re.match(r"([^#?]*)(.*)", href, re.S).groups()
    return os.path.normpath(os.path.join(directory, unquote(path))) + rest


def flat(text):
    """Text with every run of white space collapsed to one space, and trimmed."""
    return " ".join(text.split())


def text_with_refs(el, refs):
    """The text of el. Each ref in it is appended to refs, and its text is preceded by a marker so that its place in the text can be found."""
    out = [el.text or ""]
    for child in el:
        if child.tag == REF:
            refs.append(child)
            out.append("\x00%d\x00" % (len(refs) - 1) + "".join(child.itertext()))
        else:
            out.append(text_with_refs(child, refs))
        out.append(child.tail or "")
    return "".join(out)


def content_words(text):
    """The content words of a warrant, as a multiset: see WHAT IS COMPARED."""
    previous = None
    while previous != text:                       # innermost parentheses first
        previous, text = text, re.sub(r"\([^()]*\)", " ", text)
    words = re.findall(r"[a-z0-9]+(?:['’-][a-z0-9]+)*", text.lower())
    return Counter(w for w in words if w not in FUNCTION_WORDS)


def child_text(par, name):
    found = par.xpath("a:%s" % name, namespaces=NS)
    return flat("".join(found[0].itertext())) if found else None


class Paragraph:
    """What is compared of one paragraph of either file."""

    def __init__(self, par, original, directory):
        self.directory = directory
        self.eid, self.cls, self.refers = identity(par, original), par.get("class"), par.get("refersTo")
        self.num, self.heading = child_text(par, "num"), child_text(par, "heading")
        ps = par.xpath("a:content/a:p", namespaces=NS)
        self.sentences = []
        self.inline_refs, self.tail_refs = [], []
        self.sql_blocks = [flat("".join(b.itertext())) for b in par.xpath("a:content/a:block", namespaces=NS)]
        if original:
            self._read_original(ps)
        else:
            self._read_regenerated(ps)

    def _read_original(self, ps):
        self.tails = []
        for k, p in enumerate(ps):
            refs = []
            full = flat(text_with_refs(p, refs))
            cut = full.rfind(MARKER[self.cls]) if self.cls in MARKER and k == 0 else -1
            body, tail = (full[:cut], full[cut + 1:]) if cut > 0 else (full, "")
            for i, ref in enumerate(refs):
                (self.tail_refs if cut > 0 and full.find("\x00%d\x00" % i) > cut else self.inline_refs).append(Ref(flat("".join(ref.itertext())), ref.get("href"), self.directory))
            self.sentences.append(re.sub("\x00\\d+\x00", "", body))
            self.tails.append(re.sub("\x00\\d+\x00", "", tail))

    def _read_regenerated(self, ps):
        self.refs = []
        for k, p in enumerate(ps):
            refs = []
            self.sentences.append(flat(re.sub("\x00\\d+\x00", "", text_with_refs(p, refs))))
            if k > 0:
                self.refs.extend(Ref(flat("".join(r.itertext())), r.get("href"), self.directory) for r in refs)
            else:
                self.inline_refs.extend(Ref(flat("".join(r.itertext())), r.get("href"), self.directory) for r in refs)

    @property
    def text(self):
        return self.sentences[0] if self.sentences else ""


class Ref:
    """A ref: its text, its href as its file spells it, and what the href names."""

    def __init__(self, text, href, directory):
        self.text, self.href, self.names = text, href, names(href, directory)


def identity(paragraph, original):
    """The id that a paragraph is known by: the eId of the original's, the GUID of the regenerated file's."""
    return paragraph.get("eId") if original else paragraph.get("GUID")


def classed(tree):
    return {identity(p, tree.original): tree.read(p) for p in tree.paragraphs if p.get("class")}


class Tree:
    def __init__(self, path, original):
        self.original = original
        self.root = etree.parse(path)
        self.directory = os.path.dirname(os.path.abspath(path))
        self.paragraphs = self.root.xpath("//a:mainBody//a:paragraph", namespaces=NS)

    def read(self, par):
        return Paragraph(par, self.original, self.directory)

    def unclassed_by_section(self):
        """For each section whose num is in UNCLASSED_SECTIONS, its unclassed paragraphs in order."""
        out = {}
        for section in self.root.xpath("//a:mainBody//a:section", namespaces=NS):
            num = child_text(section, "num")
            if num in UNCLASSED_SECTIONS:
                out[num] = [self.read(p) for p in section.xpath(".//a:paragraph[not(@class)]", namespaces=NS)]
        return out


def warrant_words_original(par):
    tail = par.tails[0]
    return content_words(tail[len("Warrant:"):] if tail.startswith("Warrant:") else "")


def warrant_words_regenerated(par):
    """The content words of the warrants of a regenerated legal contention, and the sentences that are neither the contention, a warrant nor existing law."""
    words, foreign = Counter(), []
    for sentence in par.sentences[1:]:
        if sentence.startswith("Warranted by"):
            words += content_words(re.sub(r"^Warranted by\s*:?", "", sentence))
        elif not sentence.startswith("Existing law:"):
            foreign.append(sentence)
    return words, foreign


def compare(orig, regen):
    """The differences between a paragraph of the original and its pair: a list of (aspect, what)."""
    found = []
    if orig.text != regen.text:
        found.append(("text", "the original has %r, the regenerated file has %r" % (orig.text, regen.text)))
    if orig.cls:
        if (orig.num, orig.heading) != (regen.num, regen.heading):
            found.append(("num/heading", "the original has %r and %r, the regenerated file has %r and %r" % (orig.num, orig.heading, regen.num, regen.heading)))
        if orig.cls != regen.cls:
            found.append(("class", "the original has %r, the regenerated file has %r" % (orig.cls, regen.cls)))
        if orig.refers != regen.refers:
            found.append(("refersTo", "the original has %r, the regenerated file has %r" % (orig.refers, regen.refers)))
    else:
        if len(orig.sentences) != len(regen.sentences):
            found.append(("text", "the original has %d sentences, the regenerated file has %d" % (len(orig.sentences), len(regen.sentences))))
        else:
            found.extend(("text", "sentence %d: the original has %r, the regenerated file has %r" % (i + 1, o, r))
                         for i, (o, r) in enumerate(zip(orig.sentences, regen.sentences)) if i > 0 and o != r)
    if orig.cls == LEGAL:
        want = warrant_words_original(orig)
        got, foreign = warrant_words_regenerated(regen)
        if want != got:
            found.append(("warrant", "words only in the original: %s; words only in the regenerated file: %s" %
                          (sorted((want - got).elements()), sorted((got - want).elements()))))
        for sentence in foreign:
            found.append(("warrant", "the regenerated file has a sentence that is neither a warrant nor existing law: %r" % sentence))
    if orig.cls in (FACTUAL, ANTICIPATED):
        kept = {ref.names for ref in regen.refs}
        lost = sorted(ref.href for ref in orig.tail_refs if ref.names not in kept)
        if lost:
            found.append(("evidence", "hrefs of the original that the regenerated file lacks: %s" % lost))
    return found


# ------------------------------------------------------------------------------------------------ what is expected to differ

PREFACE_KINDS = ("docTitle", "docType", "courtType", "docProponent", "docDate")


def preface(tree):
    """The paragraphs of the preface: the text of each that has an element of the vocabulary, by the element, and the text of the others, in order."""
    kinds, plain = {}, []
    for p in tree.root.xpath("//a:preface/a:p", namespaces=NS):
        text = flat("".join(p.itertext()))
        kind = next((k for k in PREFACE_KINDS if p.xpath("a:" + k, namespaces=NS)), None)
        if kind:
            kinds[kind] = text
        else:
            plain.append(text)
    return kinds, plain


def preface_rows(original, regenerated):
    """(hard differences, rows of what is expected to differ) of the two prefaces: the title must be the same, and the rest is compared against the table."""
    (ok, op), (rk, rp) = preface(original), preface(regenerated)
    hard = [("preface", "title", "the original has %r, the regenerated file has %r" % (ok.get("docTitle"), rk.get("docTitle")))] if ok.get("docTitle") != rk.get("docTitle") else []
    rows = [("preface", kind, ok.get(kind, ""), rk.get(kind, "")) for kind in PREFACE_KINDS[1:] if ok.get(kind, "") != rk.get(kind, "")]
    rows += [("preface", "paragraph %d" % (i + 1), op[i] if i < len(op) else "", rp[i] if i < len(rp) else "")
             for i in range(max(len(op), len(rp))) if (op[i] if i < len(op) else "") != (rp[i] if i < len(rp) else "")]
    return hard, rows


def structure(tree):
    """The parts, sections, subsections and block containers that have a numeral or a heading: (element, num, heading), in order."""
    nodes = tree.root.xpath("//a:mainBody//*[self::a:part or self::a:section or self::a:subsection] | //a:conclusions//a:blockContainer[a:num]", namespaces=NS)
    return [(etree.QName(e).localname, child_text(e, "num") or "", child_text(e, "heading") or "") for e in nodes]


def structure_rows(original, regenerated):
    """Rows for the structure that is not the same in both: a heading, where the numeral is the same, and a node that is only in one of the files."""
    only_original, only_regenerated = structure(original), structure(regenerated)
    for item in list(only_original):
        if item in only_regenerated:
            only_original.remove(item)
            only_regenerated.remove(item)
    rows = []
    for item in list(only_original):
        match = next((r for r in only_regenerated if r[0] == item[0] and r[1] and r[1] == item[1]), None)
        if match:
            rows.append((item[1], "heading", item[2], match[2]))
            only_original.remove(item)
            only_regenerated.remove(match)
    rows += [("structure", "only in the original", " ".join(x).strip(), "") for x in only_original]
    rows += [("structure", "only in the regenerated file", "", " ".join(x).strip()) for x in only_regenerated]
    return rows


def paragraph_rows(name, orig, regen):
    """Rows for what a pair of paragraphs does not say alike, and is expected not to: the evidence, the derivation, the refs inside the text, the number."""
    rows = []
    if orig.cls in (FACTUAL, ANTICIPATED) and orig.tails and orig.tails[0] != " ".join(regen.sentences[1:]):
        rows.append((name, "evidence", orig.tails[0], " ".join(regen.sentences[1:])))
    said = " ".join(regen.sentences + regen.sql_blocks)   # a query is said in a p, or in a block named sql, which is where the typed paper writes the means of derivation
    rows += [(name, "derivation", sql, "") for sql in orig.sql_blocks if sql not in said]
    carried = {ref.names for ref in regen.inline_refs}
    rows += [(name, "inline ref", "%s (%s)" % (ref.text, ref.href), "") for ref in orig.inline_refs if ref.names not in carried]
    if not orig.cls and (orig.num or "") != (regen.num or ""):
        rows.append((name, "paragraph number", orig.num or "", regen.num or ""))
    return rows


def read_table(path):
    """The rows of a table of expected differences."""
    rows = []
    with open(path, encoding="utf-8") as f:
        for number, line in enumerate(f, 1):
            line = line.rstrip("\n")
            if not line or line.startswith("#"):
                continue
            fields = tuple(line.split("\t"))
            if len(fields) != 4:
                raise ValueError("%s:%d: a row has four fields separated by tabs, and this has %d" % (path, number, len(fields)))
            rows.append(fields)
    return rows


TABLE_HEADER = """# What the regenerated Akoma Ntoso is expected not to say as the original certification says it: written by 'python3 -I tools/roundtrip.py --write-expected', read by
# 'python3 -I tools/roundtrip.py --expected', which fails on a difference that is not in it and on a row that is no longer a difference. Four fields, separated by tabs:
# the scope (a paragraph, a section, the preface), the aspect, what the original has, what the regenerated file has.
"""


def main(argv):
    args, table, write = argv[1:], None, None
    while args and args[0] in ("--expected", "--write-expected"):
        if len(args) < 2:
            args = []
            break
        if args[0] == "--expected":
            table = args[1]
        else:
            write = args[1]
        args = args[2:]
    if len(args) != 2 or (table and write):
        print(__doc__.split("\n\n")[0] + "\n\nUsage: python3 -I roundtrip.py [--expected TABLE | --write-expected TABLE] <original.akn.xml> <regenerated.akn.xml>", file=sys.stderr)
        return 2
    try:
        original, regenerated = Tree(args[0], True), Tree(args[1], False)
        expected = read_table(table) if table else []
    except (OSError, etree.XMLSyntaxError, ValueError) as e:
        print("cannot read a file: %s" % e, file=sys.stderr)
        return 2

    differences, compared, rows = [], 0, []
    orig_classed, regen_classed = classed(original), classed(regenerated)
    pairs = []
    for eid, orig in orig_classed.items():
        regen = regen_classed.get(eid)
        if regen is None:
            differences.append((eid, "missing", "the paragraph is not in the regenerated file"))
        else:
            pairs.append((eid, orig, regen))
    for eid in regen_classed:
        if eid not in orig_classed:
            differences.append((eid, "extra", "the paragraph is not in the original"))
    orig_sections, regen_sections = original.unclassed_by_section(), regenerated.unclassed_by_section()
    for num, plain in orig_sections.items():
        regen_plain = regen_sections.get(num, [])
        for k, orig in enumerate(plain):
            if k < len(regen_plain):
                pairs.append(("%s paragraph %d" % (num, k + 1), orig, regen_plain[k]))
            else:
                differences.append(("%s paragraph %d" % (num, k + 1), "missing", "the paragraph is not in the regenerated file"))
        for k in range(len(plain), len(regen_plain)):
            differences.append(("%s paragraph %d" % (num, k + 1), "extra", "the paragraph is not in the original"))
    for num in regen_sections:
        if num not in orig_sections:
            differences.append((num, "extra", "the section's paragraphs are not in the original"))

    for name, orig, regen in pairs:
        compared += 1
        rows += paragraph_rows(name, orig, regen)
        for aspect, what in compare(orig, regen):
            differences.append((name, aspect, what))
    hard, preface_differences = preface_rows(original, regenerated)
    differences += hard
    rows += preface_differences + structure_rows(original, regenerated)

    for name, aspect, what in differences:
        print("%s: %s differs: %s" % (name, aspect, what) if aspect not in ("missing", "extra") else "%s: %s: %s" % (name, aspect.upper(), what))
    if write:
        with open(write, "w", encoding="utf-8") as f:
            f.write(TABLE_HEADER + "".join("\t".join(row) + "\n" for row in sorted(rows)))
        print("expected differences written: %d rows to %s" % (len(rows), write))
        new_rows, gone_rows = [], []
    else:
        new_rows = [row for row in rows if row not in expected]
        gone_rows = [row for row in expected if row not in rows]
        for scope, aspect, was, is_ in new_rows:
            print("NEW: %s: %s: the original has %r, the regenerated file has %r" % (scope, aspect, was, is_))
        for scope, aspect, was, is_ in gone_rows:
            print("GONE: %s: %s is no longer a difference (the original has %r, the regenerated file had %r): it is no longer expected" % (scope, aspect, was, is_))
    by_aspect = ", ".join("%s %d" % (aspect, n) for aspect, n in sorted(Counter(row[1].split(" ")[0] if row[0] == "preface" else row[1] for row in rows).items()))
    print("expected to differ (%s): %d%s" % (table or write or "no table", len(rows) - len(new_rows), " (%s)" % by_aspect if rows else ""))
    problems = len(differences) + len(new_rows) + len(gone_rows)
    print("paragraphs compared: %d | differences: %d" % (compared, problems))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
