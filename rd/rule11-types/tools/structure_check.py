"""What XPath 1.0 cannot say about a generated XHTML document that is a paper under Federal Rule of Civil Procedure 11, and the oracles that are run together.

Usage: python3 -I tools/structure_check.py [--all] [--rule FILE] [--outline FILE] [--rng FILE] [--sch FILE] [--markdown FILE] [--notes] DOCUMENT.xhtml...

This is Oracle 2, the part of it that is Python. The structure of a document, and the state that it is in, are stated in ISO Schematron (tools/rule11-xhtml.sch),
which says what XPath 1.0 can say, and is run on two XSLT engines (tools/Schematron.java on the JDK's, tools/schematron_check.py on libxslt).
What XPath 1.0 cannot say is said here:

  * every word of the rule that a document uses (a span of class rule) is a verbatim fragment of the text of the rule (sources/frcp11.txt), at word boundaries
    and ignoring the capital of the first letter, and of the phrase of the provision that it names (spec/rule11-outline.tsv), which the span names in
    data-provision and which the outline has: XPath cannot read a file;
  * the forms of the origins of the content and datum spans, and who owns each (the paper, or the paragraph that the span stands in), and that the signers are
    numbered in order: they are regular expressions over a path, and a comparison of an id with the position of a node (the Schematron has the forms of the origins
    more coarsely);
  * the lead-in of subdivision (b): its sentence is the rule's own words, the text that the rule has between the caption of (b) and paragraph (1), with the five phrases
    of the outline (b.lead.*) in the rule's order, and nothing else;
  * the forms of the numerals (a subdivision label such as (b)(2), an item number such as 7.), which are regular expressions;
  * the SHA-256 that a signature binds: the digest in the signed sentence is the digest of the text of the identity and of subdivision (b), as spec/xhtml-format.md
    defines it, recomputed from the XHTML;
  * the Markdown rendition beside a document says what the XHTML says, in the same order, and nothing else.

Two things that the Schematron states as well are stated here a second time, in another language: that the item numbers ascend within a section and are not used twice
in (b)(3) and (b)(4), and the spans of the headings (the numeral, a space, the rule's words of each caption of the rule). The mutations that break them name both oracles.

They do not use the Java types, the composer or the renderer, so a mistake in the code that built a document is not repeated here. Oracle 1 is the RELAX NG
grammar generated from the Java types (spec/rule11-document.rng); with --all this program also runs it, by lxml and by xmllint (two builds of libxml2), runs the
Schematron by lxml, and prints every oracle's verdict together.

Every violation is printed on a line of its own, begins with the provision of Rule 11 it is a violation of, and carries a short code:

    Rule 11(b)(2) [b.2.existing] rule-span: 'Justified by' is not a verbatim fragment of the rule (at ... > FX-L2)

Exit status: 0 if no oracle rejects any document, 1 if one does, 2 if the oracle itself cannot be set up (a missing file, an outline that is not in the rule).
"""
import argparse
import hashlib
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unicodedata
from collections import namedtuple

from lxml import etree

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
DEFAULT_RULE = os.path.join(ROOT, "sources", "frcp11.txt")
DEFAULT_OUTLINE = os.path.join(ROOT, "spec", "rule11-outline.tsv")
DEFAULT_RNG = os.path.join(ROOT, "spec", "rule11-document.rng")
DEFAULT_SCH = os.path.join(HERE, "rule11-xhtml.sch")

XH = "http://www.w3.org/1999/xhtml"
ORACLES = ("rng-lxml", "rng-xmllint", "schematron", "structure")


class SetupError(Exception):
    """The oracle cannot be set up: its inputs are missing or inconsistent. This is not a verdict on any document."""


# ---------------------------------------------------------------------------------------------------------------------------- the rule and its outline

def norm(s):
    """White space, quotation marks and dashes normalised as tools/check_outline.py does; the case is kept."""
    s = unicodedata.normalize("NFKC", s)
    for a, b in (("‘", "'"), ("’", "'"), ("“", '"'), ("”", '"'), ("–", "-"), ("—", "-"), ("−", "-"), ("\xa0", " ")):
        s = s.replace(a, b)
    return re.sub(r"\s+", " ", s).strip()


def word_aligned_in(haystack, needle):
    """Whether needle occurs in haystack and starts and ends at a word boundary: 'signed' is not in 'an unsigned paper'."""
    if not needle:
        return False
    start = 0
    while True:
        i = haystack.find(needle, start)
        if i < 0:
            return False
        j = i + len(needle)
        before = i == 0 or not needle[0].isalnum() or not haystack[i - 1].isalnum()
        after = j == len(haystack) or not needle[-1].isalnum() or not haystack[j].isalnum()
        if before and after:
            return True
        start = i + 1


def verbatim_in(haystack, text):
    """text, ignoring the capital of its first letter, is a verbatim fragment of haystack (both already normalised by norm)."""
    t = norm(text)
    forms = {t}
    if t:
        forms.add(t[0].lower() + t[1:])
        forms.add(t[0].upper() + t[1:])
    return any(word_aligned_in(haystack, f) for f in forms)


class Rule:
    """The text of Rule 11 and the outline of its provisions, as this oracle reads them."""

    def __init__(self, rule_path=DEFAULT_RULE, outline_path=DEFAULT_OUTLINE):
        for path in (rule_path, outline_path):
            if not os.path.isfile(path):
                raise SetupError("missing input: " + path)
        with open(rule_path, encoding="utf-8") as f:
            lines = f.read().splitlines()
        end = next((i for i, line in enumerate(lines) if line.strip() == "Notes"), len(lines))
        self.text = norm(" ".join(line for line in lines[:end] if line.strip()))
        self.phrases = {}
        self.dispositions = {}
        with open(outline_path, encoding="utf-8") as f:
            rows = [line.rstrip("\n").split("\t") for line in f.read().splitlines()[1:] if line.strip()]
        for row in rows:
            if len(row) != 4:
                raise SetupError("the outline has a row that does not have four columns: " + repr(row[:1]))
            pid, disposition, phrase, _ = row
            self.phrases[pid] = norm(phrase)
            self.dispositions[pid] = disposition
        cursor = 0
        folded = self.text.lower()
        for pid, phrase in self.phrases.items():
            i = folded.find(phrase.lower(), cursor)
            if i < 0:
                raise SetupError("the outline's phrase %s is not in the rule's text, in order: %s" % (pid, phrase[:60]))
            cursor = i + len(phrase)
        # The lead-in of (b): what the rule says after the caption of (b) and before paragraph (1), and the provisions that the outline divides it into.
        found = re.search(r"\(b\) Representations to the Court\. (.*?:) \(1\) ", self.text)
        if not found:
            raise SetupError("the rule's text has no lead-in between the caption of (b) and paragraph (1)")
        self.lead_in = found.group(1)
        self.lead_in_provisions = [pid for pid in self.phrases if pid.startswith("b.lead.")]
        if not self.lead_in_provisions:
            raise SetupError("the outline has no phrase of the lead-in of (b)")

    def has(self, pid):
        return pid in self.phrases

    def cite(self, pid):
        """'Rule 11(b)(2)' for b.2.existing: the subdivision of the rule that an outline id names."""
        parts = pid.split(".")
        if parts[0] == "t":
            return "Rule 11"
        if parts[0] == "b" and len(parts) > 1 and parts[1] in "1234":
            return "Rule 11(b)(%s)" % parts[1]
        if parts[0] == "c" and len(parts) > 1 and parts[1].isdigit():
            return "Rule 11(c)(%s)" % parts[1]
        return "Rule 11(%s)" % parts[0]

    def in_rule(self, text):
        return verbatim_in(self.text, text)

    def in_phrase(self, pid, text):
        return pid in self.phrases and verbatim_in(self.phrases[pid], text)


# ---------------------------------------------------------------------------------------------------------------------------- the findings

Violation = namedtuple("Violation", "code provision message where")


def render_violation(rule, v):
    return "%s [%s] %s: %s (at %s)" % (rule.cite(v.provision), v.provision, v.code, v.message, v.where)


def q(name):
    return "{%s}%s" % (XH, name)


def is_element(x):
    return isinstance(x.tag, str)


def kids(el, name=None):
    return [c for c in el if is_element(c) and (name is None or c.tag == q(name))]


def text_of(el):
    return "".join(el.itertext())


# ---------------------------------------------------------------------------------------------------------------------------- what the rule and the format say about origins and captions
# Hand-written from the text of the rule and from spec/xhtml-format.md. These tables are this oracle's reading and are not read from the Java types.

ID_RE = re.compile(r"[A-Za-z0-9][A-Za-z0-9._-]*\Z")
NUMERAL_RE = re.compile(r"(?:\([a-z0-9]+\))+\Z|[0-9]+\.\Z")
WORDS_RE = re.compile(r"[A-Z][A-Z0-9_]*\Z")

# The ids that Rule 11's own labels give: (a), (b), (b)(1) to (b)(4).
LABELLED_IDS = {"a": "(a)", "b": "(b)", "b_1": "(b)(1)", "b_2": "(b)(2)", "b_3": "(b)(3)", "b_4": "(b)(4)"}

# The paragraphs whose items are numbered by the paper's author.
NUMBERED = {"LegalContentionParagraph", "SupportedParagraph", "IdentifiedParagraph", "WarrantedDenialParagraph", "BeliefDenialParagraph"}

# The provision that a node stands under, for the message about anything inside it.
NODE_PROVISION = {
    "Identity": "a.s1.paper", "IdentityParagraph": "b.lead.presenting", "SignedPart": "a.s1.signed", "UnsignedPart": "a.s4.unsigned", "SignerParagraph": "a.s1.signed",
    "SignedParagraph": "a.s1.signed", "UnsignedParagraph": "a.s4.unsigned", "VerificationParagraph": "a.s3", "RepresentationsPart": "b.caption",
    "LeadInSection": "b.lead.presenting", "LeadInParagraph": "b.lead.presenting", "InquiryAccountParagraph": "b.lead.inquiry",
    "PurposeSection": "b.1.purpose", "PurposeParagraph": "b.1.purpose", "LegalContentionsSection": "b.2.contentions", "LegalContentionParagraph": "b.2.existing",
    "FactualContentionsSection": "b.3.contentions", "SupportedSubsection": "b.3.support", "SupportedParagraph": "b.3.support", "IdentifiedSubsection": "b.3.identified",
    "IdentifiedParagraph": "b.3.identified", "DenialsSection": "b.4.denials", "NoDenialsParagraph": "b.4.denials", "WarrantedDenialsSubsection": "b.4.warranted",
    "WarrantedDenialParagraph": "b.4.warranted", "BeliefDenialsSubsection": "b.4.identified", "BeliefDenialParagraph": "b.4.belief",
}

_I = r"[A-Za-z0-9][A-Za-z0-9._-]*"
_N = r"[1-9][0-9]*"
PAPER_FORMS = {
    "title": r"title", "court": r"court", "proponent": r"proponent", "matter": r"matter", "date": r"date", "purpose": r"purpose", "inquiry": r"inquiry", "denials": r"denials",
    "affidavit": r"affidavit/(?:declarant|text)", "signature": r"signature/(?:date|digest)",
    "signer": r"signer\[%s\]/(?:name|contact/(?:address|email|telephone))" % _N,
}
PARAGRAPH_FORMS = {
    "text": r"text", "heading": r"heading", "denies": r"denies", "source": r"source",
    "authorities": r"warrant\[%s\]/authorities/%s" % (_N, _I), "argument": r"warrant\[%s\]/argument" % _N, "anchors": r"warrant\[%s\]/anchors/%s" % (_N, _I),
    "support": r"support/%s" % _I, "derivation": r"derivation/%s" % _I, "identification": r"identification/(?:what|why|plan)", "denial-identification": r"identification/what",
}
# The forms of origin that the spans of each kind of node may have.
ORIGINS_IN = {
    "Identity": ("title",), "IdentityParagraph": ("court", "proponent", "matter", "date"), "SignerParagraph": ("signer",), "SignedParagraph": ("signature",),
    "VerificationParagraph": ("affidavit",), "InquiryAccountParagraph": ("inquiry",), "PurposeParagraph": ("purpose",), "NoDenialsParagraph": ("denials",),
    "LegalContentionParagraph": ("text", "heading", "authorities", "argument", "anchors"),
    "SupportedParagraph": ("text", "support", "derivation"), "IdentifiedParagraph": ("text", "identification", "source"),
    "WarrantedDenialParagraph": ("denies", "support", "derivation"), "BeliefDenialParagraph": ("denies", "denial-identification"),
}

ORIGIN_RE = {k: re.compile("(?:%s)\\Z" % v) for k, v in dict(PAPER_FORMS, **PARAGRAPH_FORMS).items()}
PAPER_LEVEL = set(PAPER_FORMS)


# ---------------------------------------------------------------------------------------------------------------------------- the checker

class Checker:
    """Reads one document and finds every place where it is not what Rule 11 specifies of a paper in its state."""

    def __init__(self, rule):
        self.rule = rule
        self.found = []
        self.notes = []

    # ------------------------------------------------------------------ reporting

    def fail(self, code, provision, message, el=None):
        if not self.rule.has(provision):
            raise SetupError("the oracle cites a provision that the outline does not have: " + provision)
        self.found.append(Violation(code, provision, message, self.where(el)))

    def note(self, message):
        self.notes.append(message)

    def where(self, el):
        if el is None:
            return "the document"
        chain = []
        while el is not None:
            if is_element(el) and el.get("data-id"):
                chain.append(el.get("data-id"))
            elif is_element(el) and el.tag == q("p") and el.get("data-type"):
                parent = el.getparent()
                chain.append("%s[%d]" % (el.get("data-type"), (kids(parent, "p").index(el) + 1) if parent is not None else 0))
            el = el.getparent()
        return " > ".join(reversed(chain)) or "the document"

    def provision_of(self, el):
        """The provision that the nearest enclosing node of el stands under."""
        while el is not None:
            if is_element(el) and el.tag in (q("section"), q("article")):
                if el.tag == q("article"):
                    return "t.title"
                kind = el.get("data-type")
                if kind in NODE_PROVISION:
                    return NODE_PROVISION[kind]
                if el.get("data-id") == "a":
                    return "a.caption"
            el = el.getparent()
        return "t.title"

    # ------------------------------------------------------------------ entry

    def check(self, tree, markdown=None):
        """The violations of what XPath 1.0 cannot say. A document that is not an html element with one article is left to the Schematron, which says so."""
        root = tree.getroot()
        articles = root.xpath("h:body/h:article", namespaces={"h": XH}) if root.tag == q("html") else []
        if len(articles) == 1:
            article = articles[0]
            self.rule_spans(article)
            self.lead_in(article)
            self.numerals(article)
            self.origins(article)
            self.headings(article)
            self.numbers(article)
            self.binding(article)
            if markdown is not None:
                self.markdown(article, markdown)
        return self.found

    # ------------------------------------------------------------------ spans

    def rule_spans(self, article):
        for el in article.iter(q("span")):
            if el.get("class") == "rule":
                self.rule_span(el, el.text or "")

    def numerals(self, article):
        for el in article.iter(q("span")):
            if el.get("class") == "numeral":
                text = el.text or ""
                if text != text.strip():
                    self.fail("whitespace", self.provision_of(el), "white space was added to the numeral %r" % text, el)
                elif not NUMERAL_RE.match(text):
                    self.fail("numeral", self.provision_of(el), "%r is not a subdivision label such as (b)(2) or an item number such as 7." % text, el)

    def rule_span(self, el, text):
        provision = self.provision_of(el)
        words, pid = el.get("data-words"), el.get("data-provision")
        if not words or not WORDS_RE.match(words):
            self.fail("rule-span", provision, "a rule span has no data-words naming its words: %r" % words, el)
        if not pid:
            self.fail("rule-span", provision, "the rule span %r has no data-provision" % text, el)
            return
        if not self.rule.has(pid):
            self.fail("rule-span", provision, "the rule span %r names a provision that the outline of the rule does not have: %r" % (text, pid), el)
            return
        if text != text.strip() or "  " in text:
            self.fail("whitespace", pid, "white space was added to the rule's words %r" % text, el)
            return
        if not self.rule.in_rule(text):
            self.fail("rule-span", pid, "%r is not a verbatim fragment of the rule" % text, el)
        elif not self.rule.in_phrase(pid, text):
            self.fail("rule-span", pid, "%r is not a verbatim fragment of the phrase of provision %s: %r" % (text, pid, self.rule.phrases[pid]), el)
        if provision.startswith("b.4") and pid == "b.3.identified":
            self.note("%s: the words %r in subdivision (b)(4) cite provision b.3.identified, though the outline has b.4.identified for the same words (at %s)"
                      % (self.rule.cite("b.4.identified"), text, self.where(el)))

    # ------------------------------------------------------------------ the lead-in of (b)

    def lead_in(self, article):
        """The lead-in of (b) is the rule's own sentence: its rule spans are the five phrases of the outline, in the order of the outline, and the whole text of the sentence is what the
        rule says between the caption of (b) and paragraph (1)."""
        for p in article.iter(q("p")):
            if p.get("data-type") != "LeadInSentence":
                continue
            spans = [s for s in p.iter(q("span")) if s.get("class") == "rule"]
            provisions = [s.get("data-provision") for s in spans]
            if provisions != self.rule.lead_in_provisions:
                self.fail("lead-in", "b.lead.presenting", "the lead-in of (b) has the phrases %s, and the rule has %s, in that order" % (provisions, self.rule.lead_in_provisions), p)
            said = norm(text_of(p))
            if said != self.rule.lead_in:
                self.fail("lead-in", "b.lead.presenting", "the lead-in of (b) is %r, and the rule says %r" % (said, self.rule.lead_in), p)

    # ------------------------------------------------------------------ headings

    def headings(self, article):
        """The spans of the heading of each node: the captions that the rule gives its subdivisions, the title, and the numbers of the items."""
        for el in article.iter(q("section")):
            heading = next((c for c in kids(el) if re.fullmatch("h[1-5]", etree.QName(c).localname)), None)
            if heading is not None:
                self.heading_spans(el, el.get("data-type"), heading)

    def heading_spans(self, el, kind, h):
        """The captions of Rule 11 and its numerals: (a) Signature, (b) Representations to the Court, (b)(1) to (b)(4), and the items."""
        spans = kids(h)
        classes = [s.get("class") for s in spans]
        text = text_of(h)
        i = el.get("data-id")
        if i in LABELLED_IDS:
            caption = {"a": ("a.caption", "Signature"), "b": ("b.caption", "Representations to the Court"), "b_1": ("b.1.purpose", "Not being presented for any improper purpose"),
                       "b_2": ("b.2.contentions", "Claims, defenses, and other legal contentions"), "b_3": ("b.3.contentions", "Factual contentions"),
                       "b_4": ("b.4.denials", "Denials of factual contentions")}[i]
            if classes != ["numeral", "punctuation", "rule"] or spans[0].text != LABELLED_IDS[i] or spans[1].text != " " or spans[2].get("data-provision") != caption[0]:
                self.fail("heading", caption[0], "the heading of subdivision %s is %r; it is the numeral %s, a space, and the rule's words %r" % (LABELLED_IDS[i], text, LABELLED_IDS[i], caption[1]), h)
            elif spans[2].text != caption[1]:
                self.fail("heading", caption[0], "the heading of subdivision %s is %r; the rule's words are %r" % (LABELLED_IDS[i], text, caption[1]), h)
        elif kind in ("SupportedSubsection", "IdentifiedSubsection", "WarrantedDenialsSubsection", "BeliefDenialsSubsection"):
            wanted = {"SupportedSubsection": ("b.3.support", "Evidentiary support"), "IdentifiedSubsection": ("b.3.identified", "Specifically so identified"),
                      "WarrantedDenialsSubsection": ("b.4.warranted", "Warranted on the evidence"), "BeliefDenialsSubsection": ("b.4.identified", "Specifically so identified")}[kind]
            ok_provisions = {wanted[0]} | ({"b.3.identified"} if kind == "BeliefDenialsSubsection" else set())
            if classes != ["rule"] or spans[0].get("data-provision") not in ok_provisions or text != wanted[1]:
                self.fail("heading", wanted[0], "the heading of a %s is %r; it is the rule's words %r" % (kind, text, wanted[1]), h)
        elif kind == "Identity":
            if classes != ["content"]:
                self.fail("heading", "a.s1.paper", "the title of the paper is one content span", h)
        elif kind in NUMBERED:
            if not spans or classes[0] != "numeral" or not re.fullmatch(r"[0-9]+\.", spans[0].text or ""):
                self.fail("numeral", NODE_PROVISION[kind], "the heading of an item begins with its number, such as 7.; it is %r" % text, h)
            elif classes not in (["numeral"], ["numeral", "punctuation", "content"]) or (len(spans) == 3 and spans[1].text != " "):
                self.fail("heading", NODE_PROVISION[kind], "the heading of an item is its number, and for a legal contention a space and its title; it is %r" % text, h)

    # ------------------------------------------------------------------ origins

    def origins(self, article):
        document_id = article.get("data-id")
        for el in article.iter(q("span")):
            if el.get("class") not in ("content", "datum") or el.get("data-origin") is None:
                continue
            origin = el.get("data-origin")
            owner, _, path = origin.partition("/")
            node = el.getparent()
            while node is not None and node.tag != q("section"):
                node = node.getparent()
            kind = node.get("data-type") if node is not None else None
            provision = NODE_PROVISION.get(kind, "t.title")
            if not ID_RE.match(owner) or not path:
                self.fail("origin", provision, "the origin %r is not owner/path" % origin, el)
                continue
            form = next((name for name in ORIGINS_IN.get(kind, ()) if ORIGIN_RE[name].match(path)), None)
            if form is None:
                anywhere = next((name for name, rx in ORIGIN_RE.items() if rx.match(path)), None)
                self.fail("origin", provision, "the origin %r is %s in a %s" % (origin, "not a form of origin that may stand" if anywhere else "not one of the forms of origin in spec/xhtml-format.md",
                          kind), el)
                continue
            if form in PAPER_LEVEL:
                if owner != document_id:
                    self.fail("origin", provision, "the origin %r belongs to the paper, whose id is %r, and not to %r" % (origin, document_id, owner), el)
            elif owner != node.get("data-id"):
                self.fail("origin", provision, "the origin %r belongs to %r, and the paragraph it stands in is %r" % (origin, owner, node.get("data-id")), el)
            if form == "signer":
                position = [p for p in kids(node.getparent(), "section") if p.get("data-type") == "SignerParagraph"].index(node) + 1
                if not path.startswith("signer[%d]/" % position):
                    self.fail("signed", provision, "signers are numbered in order: this is signer %d and the origin is %r" % (position, origin), el)
            if form in ("authorities", "argument", "anchors"):
                position = self.warrant_position(el)
                if not path.startswith("warrant[%d]/" % position):
                    self.fail("warrant", provision, "warrants are numbered in order: the span stands in warrant %d and its origin is %r" % (position, origin), el)

    @staticmethod
    def warrant_position(span):
        """The number of the warrant that a span stands in: the sentences of its paragraph that state a warrant, counted up to the sentence of the span (a sentence of the existing law that
        an argument builds on belongs to the warrant before it); 0 for a span that is in no sentence."""
        sentence = next(span.iterancestors(q("p")), None)
        if sentence is None:
            return 0
        count = 0
        for p in kids(sentence.getparent(), "p"):
            count += p.get("data-type") in ("ExistingLawSentence", "ArgumentSentence")
            if p is sentence:
                break
        return count

    # ------------------------------------------------------------------ item numbers

    def numbers(self, article):
        for section in article.iter(q("section")):
            if section.get("data-level") == "subsection" or section.get("data-type") in ("LegalContentionsSection", "FactualContentionsSection", "DenialsSection"):
                paragraphs = [p for p in kids(section, "section") if p.get("data-level") == "paragraph"]
                if paragraphs:
                    self.ascending(section, paragraphs)
        for section in article.iter(q("section")):
            if section.get("data-type") in ("FactualContentionsSection", "DenialsSection"):
                numbers = {}
                for p in section.iter(q("section")):
                    n = self.item_number(p)
                    if n is not None:
                        if n in numbers:
                            self.fail("item-numbers", NODE_PROVISION.get(section.get("data-type")), "item number %d is used twice in %s" % (n, section.get("data-id")), p)
                        numbers[n] = p

    def item_number(self, paragraph):
        if paragraph.get("data-level") != "paragraph":
            return None
        h = [c for c in kids(paragraph) if re.fullmatch("h[1-5]", etree.QName(c).localname)]
        if not h or not kids(h[0]) or kids(h[0])[0].get("class") != "numeral":
            return None
        m = re.fullmatch(r"([0-9]+)\.", kids(h[0])[0].text or "")
        return int(m.group(1)) if m else None

    def ascending(self, section, paragraphs):
        previous = None
        for p in paragraphs:
            n = self.item_number(p)
            if n is None:
                continue
            if previous is not None and n <= previous:
                self.fail("item-numbers", NODE_PROVISION.get(section.get("data-type"), "t.title"),
                          "item numbers ascend within a section, and %d follows %d in %s" % (n, previous, section.get("data-id")), p)
            previous = n

    # ------------------------------------------------------------------ what a signature binds

    @staticmethod
    def signed_content(article):
        """The text of the identity and of subdivision (b), as spec/xhtml-format.md defines it: each node's heading on a line, each sentence on a line, then its children."""
        out = []

        def walk(node):
            for c in kids(node):
                if re.fullmatch("h[1-5]", etree.QName(c).localname):
                    out.append(text_of(c) + "\n")
            for c in kids(node, "p"):
                out.append(text_of(c) + "\n")
            for c in kids(node, "section"):
                walk(c)

        sections = kids(article, "section")
        for s in sections:
            if s.get("data-id") in ("identity", "b"):
                walk(s)
        return "".join(out)

    def binding(self, article):
        if article.get("data-state") != "signed":
            return
        digests = [s for s in article.iter(q("span")) if s.get("class") == "datum" and (s.get("data-origin") or "").endswith("/signature/digest")]
        if len(digests) != 1:
            return
        want = "sha256:" + hashlib.sha256(self.signed_content(article).encode("utf-8")).hexdigest()
        if digests[0].text != want:
            self.fail("digest", "a.s1.signed", "the signature binds the content of the paper, and the digest in the signed sentence is %s while the content digests to %s" % (digests[0].text, want), digests[0])

    # ------------------------------------------------------------------ the Markdown rendition

    def markdown(self, article, md):
        """The Markdown rendition says what the XHTML says: the same headings, at the same levels, and the same sentences, in the same order, and nothing else. The means of
        derivation (a query) is code: its text stands between backticks, which are not text; every other unit has no backtick of its own around it."""
        units = []

        def walk(node):
            heading = next((c for c in kids(node) if re.fullmatch("h[1-5]", etree.QName(c).localname)), None)
            numeral_only = heading is not None and [s.get("class") for s in kids(heading)] == ["numeral"] and node.get("data-level") == "paragraph"
            if heading is not None and not numeral_only:
                units.append(("#" * int(etree.QName(heading).localname[1]) + " " + text_of(heading), heading, False))
            for p in kids(node, "p"):
                units.append((text_of(p), p, p.get("data-type") == "DerivationSentence"))
            for c in kids(node, "section"):
                walk(c)

        for s in kids(article, "section"):
            walk(s)
        flat = re.sub(r"\s+", " ", md).strip()
        cursor, was_code = 0, False
        for unit, el, code in units:
            u = re.sub(r"\s+", " ", unit).strip()
            at = flat.find(u, cursor)
            if at < 0:
                self.fail("markdown", self.provision_of(el), "the Markdown rendition does not have, in order, the text %r" % u[:60], el)
                continue
            gap = flat[cursor:at]
            # between two units: the backticks that close the code before, the number of the paragraph, and the backticks that open the code after, and nothing else
            if not re.fullmatch(r"\s*" + (r"`+\s*" if was_code else "") + r"(?:\*\*[0-9]+\.\*\*\s*)?" + (r"`+\s*" if code else ""), gap):
                self.fail("markdown", self.provision_of(el), "the Markdown rendition has %s: %r" % ("the means of derivation not as code" if code else "text that the document does not have", gap.strip()[:60]), el)
            cursor, was_code = at + len(u), code
        rest = flat[cursor:].strip()
        if rest.strip("` ") or (was_code and not rest):
            self.fail("markdown", "t.title", "the Markdown rendition ends with %s: %r" % ("text that the document does not have" if rest.strip("` ") else "code that is not closed", rest[:60]))


# ---------------------------------------------------------------------------------------------------------------------------- the four oracles

Verdict = namedtuple("Verdict", "rejected codes messages ids", defaults=((),))   # ids: of the Schematron's assertions that failed


class Oracles:
    """The four oracles, loaded once: the grammar (read by lxml and by xmllint), the Schematron, and the assertions of this file."""

    def __init__(self, rule_path=DEFAULT_RULE, outline_path=DEFAULT_OUTLINE, rng_path=DEFAULT_RNG, sch_path=DEFAULT_SCH, want=ORACLES):
        self.rule = Rule(rule_path, outline_path)
        self.rng_path = rng_path
        self.rng = self.schematron = None
        self.xmllint = shutil.which("xmllint")
        self.unavailable = {}
        if "rng-lxml" in want:
            if os.path.isfile(rng_path):
                self.rng = etree.RelaxNG(etree.parse(rng_path))
            else:
                self.unavailable["rng-lxml"] = "no grammar at " + rng_path
        if "rng-xmllint" in want:
            if not self.xmllint:
                self.unavailable["rng-xmllint"] = "xmllint is not installed"
            elif not os.path.isfile(rng_path):
                self.unavailable["rng-xmllint"] = "no grammar at " + rng_path
        if "schematron" in want:
            if os.path.isfile(sch_path):
                from lxml import isoschematron
                self.schematron = isoschematron.Schematron(etree.parse(sch_path), store_report=True)
            else:
                self.unavailable["schematron"] = "no Schematron at " + sch_path
        self.want = tuple(o for o in ORACLES if o in want and o not in self.unavailable)

    def run(self, xml_bytes, markdown=None):
        """The verdict of each available oracle on a document, given as bytes. A document that is not well-formed is rejected by all of them."""
        verdicts = {}
        try:
            tree = etree.ElementTree(etree.fromstring(xml_bytes, etree.XMLParser(resolve_entities=False, no_network=True)))
        except etree.XMLSyntaxError as e:
            return {o: Verdict(True, ("well-formed",), (str(e),)) for o in self.want}
        if "rng-lxml" in self.want:
            ok = self.rng.validate(tree)
            verdicts["rng-lxml"] = Verdict(not ok, (), tuple("%s: %s" % (e.line, e.message) for e in self.rng.error_log)[:5])
        if "rng-xmllint" in self.want:
            with tempfile.NamedTemporaryFile(suffix=".xhtml", delete=False) as f:
                f.write(xml_bytes)
            try:
                r = subprocess.run([self.xmllint, "--noout", "--relaxng", self.rng_path, f.name], capture_output=True, text=True, timeout=120)
            finally:
                os.unlink(f.name)
            verdicts["rng-xmllint"] = Verdict(r.returncode != 0, (), tuple(r.stderr.strip().splitlines()[:5]) if r.returncode else ())
        if "schematron" in self.want:
            ok = self.schematron.validate(tree)
            ns = {"svrl": "http://purl.oclc.org/dsdl/svrl"}
            failed = self.schematron.validation_report.xpath("//svrl:failed-assert", namespaces=ns)
            codes = tuple(sorted({f.get("role") or f.get("id") or "" for f in failed}))
            messages = tuple("%s (at %s)" % (" ".join(" ".join("".join(t.itertext()).split()) for t in f.xpath("svrl:text", namespaces=ns)), f.get("location", "?")) for f in failed)
            verdicts["schematron"] = Verdict(not ok, codes, messages, tuple(sorted({f.get("id") or "" for f in failed})))
        if "structure" in self.want:
            checker = Checker(self.rule)
            found = checker.check(tree, markdown)
            verdicts["structure"] = Verdict(bool(found), tuple(sorted({v.code for v in found})), tuple(render_violation(self.rule, v) for v in found))
        return verdicts


# ---------------------------------------------------------------------------------------------------------------------------- command line

def main(argv=None):
    ap = argparse.ArgumentParser(description="What XPath 1.0 cannot say about a Rule 11 paper as XHTML; with --all, every oracle.")
    ap.add_argument("files", nargs="*", help="XHTML documents")
    ap.add_argument("--all", action="store_true", help="also run the RELAX NG grammar (lxml and xmllint) and the Schematron")
    ap.add_argument("--rule", default=DEFAULT_RULE)
    ap.add_argument("--outline", default=DEFAULT_OUTLINE)
    ap.add_argument("--rng", default=DEFAULT_RNG)
    ap.add_argument("--sch", default=DEFAULT_SCH)
    ap.add_argument("--markdown", help="a Markdown rendition to check against the (single) document; by default the .md beside each .xhtml, if there is one")
    ap.add_argument("--notes", action="store_true", help="also print the notes: things the oracle believes are wrong but that the format does not forbid")
    args = ap.parse_args(argv)
    try:
        if not args.files:
            ap.error("no documents given")
        oracles = Oracles(args.rule, args.outline, args.rng, args.sch, want=ORACLES if args.all else ("structure",))
    except SetupError as e:
        print("cannot set up the oracle: %s" % e, file=sys.stderr)
        return 2
    for name, why in oracles.unavailable.items():
        print("note: the oracle %s is not available: %s" % (name, why))
    rejected = 0
    for path in args.files:
        with open(path, "rb") as f:
            data = f.read()
        md_path = args.markdown or os.path.splitext(path)[0] + ".md"
        md = None
        if os.path.isfile(md_path):
            with open(md_path, encoding="utf-8") as f:
                md = f.read()
        verdicts = oracles.run(data, md)
        bad = [o for o, v in verdicts.items() if v.rejected]
        if bad:
            rejected += 1
        print("%s: %s" % (path, "REJECTED by " + ", ".join(bad) if bad else "accepted by " + ", ".join(verdicts)))
        for o in bad:
            for m in verdicts[o].messages:
                print("  %s: %s" % (o, m))
        if args.notes:
            try:
                checker = Checker(oracles.rule)
                checker.check(etree.ElementTree(etree.fromstring(data)), md)
                for n in checker.notes:
                    print("  note: " + n)
            except etree.XMLSyntaxError:
                pass
    print("%d document(s), %d rejected" % (len(args.files), rejected))
    return 1 if rejected else 0


if __name__ == "__main__":
    sys.exit(main())
