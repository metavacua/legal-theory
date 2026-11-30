"""Does a generated XHTML document have the structure that Federal Rule of Civil Procedure 11 specifies, and does it reflect the state of the paper?

Usage: python3 -I tools/structure_check.py [--all] [--rule FILE] [--outline FILE] [--rng FILE] [--sch FILE] [--markdown FILE] [--notes] DOCUMENT.xhtml...

This is Oracle 2. Its assertions are written by hand from the TEXT OF THE RULE (sources/frcp11.txt) and from the format in spec/xhtml-format.md. They do not
use the Java types, the composer or the renderer, so a mistake in the code that built a document is not repeated here. Oracle 1 is the RELAX NG grammar
generated from the Java types (spec/rule11-document.rng); with --all this program also runs it, with two implementations (lxml, and xmllint), and runs the
same assertions a second time in ISO Schematron (tools/rule11-xhtml.sch), so that every oracle's verdict is printed together.

Every violation is printed on a line of its own, begins with the provision of Rule 11 it is a violation of, and carries a short code that the Schematron
uses for the same assertion:

    Rule 11(b)(2) [b.2.existing] warrant: the legal contention FX-L2 has no sentence labelled "Warranted by" (at ... > FX-L2)

What it checks, by provision:
  11(a)  after the identity come subdivision (a) and then (b); a signed document has at least one signer paragraph, each with a capacity word ("attorney
         of record" or "unrepresented party") and the signer's address, e-mail address and telephone number, and has no "Unsigned." sentence; an unsigned
         document has the "Unsigned." sentence, no signer paragraph and no "Signed:" sentence; data-state agrees with which of these is present; a
         verification paragraph has an affidavit sentence; the digest of a signed document is the SHA-256 of what the signature binds.
  11(b)  paragraphs (1) to (4) in order; every legal contention has a sentence labelled "Warranted by", and an existing-law warrant names an authority;
         every factual contention under "Evidentiary support" has an "Evidentiary support:" sentence naming an item, and none under "Specifically so
         identified" has one; a denial is under "Warranted on the evidence" with that sentence, or under "Specifically so identified" with the belief
         sentence; sentences exist only in paragraphs.
  also   every rule span has data-words and data-provision and its text is a verbatim fragment of the rule and of the phrase of its provision; no text
         outside spans; no white space added; every origin has a form of the format and the right owner; numerals have their forms; item numbers ascend.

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


# ---------------------------------------------------------------------------------------------------------------------------- what the rule says about the shape of a paper
# Hand-written from the text of the rule and from spec/xhtml-format.md. These tables are this oracle's reading and are not read from the Java types.

ID_RE = re.compile(r"[A-Za-z0-9][A-Za-z0-9._-]*\Z")
NUMERAL_RE = re.compile(r"(?:\([a-z0-9]+\))+\Z|[0-9]+\.\Z")
WORDS_RE = re.compile(r"[A-Z][A-Z0-9_]*\Z")
DIGEST_RE = re.compile(r"sha256:[0-9a-f]{64}\Z")
PUNCTUATION_CHARS = set(" .,:;()—-")

# Which node types hold which, in order. A word is a data-type; the operators are those of a regular expression over words.
NODE_MODELS = {
    "Identity": "IdentityParagraph",
    "SignedPart": "SignerParagraph+ SignedParagraph VerificationParagraph?",
    "UnsignedPart": "UnsignedParagraph VerificationParagraph?",
    "RepresentationsPart": "PurposeSection LegalContentionsSection FactualContentionsSection DenialsSection",
    "PurposeSection": "PurposeParagraph",
    "LegalContentionsSection": "LegalContentionParagraph*",
    "FactualContentionsSection": "SupportedSubsection? IdentifiedSubsection?",
    "SupportedSubsection": "SupportedParagraph+",
    "IdentifiedSubsection": "IdentifiedParagraph+",
    "DenialsSection": "(NoDenialsParagraph|WarrantedDenialsSubsection? BeliefDenialsSubsection?)",
    "WarrantedDenialsSubsection": "WarrantedDenialParagraph+",
    "BeliefDenialsSubsection": "BeliefDenialParagraph+",
}

# Which sentences a paragraph holds, in order.
PARAGRAPH_MODELS = {
    "IdentityParagraph": "CategorySentence CourtSentence ProponentSentence DateSentence MatterSentence",
    "UnsignedParagraph": "UnsignedSentence EmptyContactSentence",
    "SignerParagraph": "SignerSentence ContactSentence",
    "SignedParagraph": "SignedSentence",
    "VerificationParagraph": "VerificationSentence",
    "PurposeParagraph": "StatementSentence",
    "LegalContentionParagraph": "StatementSentence (ExistingLawSentence|ArgumentSentence AnchorsSentence?)+",
    "SupportedParagraph": "StatementSentence SupportSentence (SpecificSentence|LikelySentence|PlanSentence)*",
    "IdentifiedParagraph": "StatementSentence (SpecificSentence|LikelySentence|PlanSentence)* IdentifiedAtSentence?",
    "NoDenialsParagraph": "StatementSentence",
    "WarrantedDenialParagraph": "StatementSentence WarrantedOnEvidenceSentence",
    "BeliefDenialParagraph": "StatementSentence BeliefSentence",
}

LEVELS = {
    "Identity": "section", "SignedPart": "part", "UnsignedPart": "part", "RepresentationsPart": "part",
    "PurposeSection": "section", "LegalContentionsSection": "section", "FactualContentionsSection": "section", "DenialsSection": "section",
    "SupportedSubsection": "subsection", "IdentifiedSubsection": "subsection", "WarrantedDenialsSubsection": "subsection", "BeliefDenialsSubsection": "subsection",
}
for _paragraph in PARAGRAPH_MODELS:
    LEVELS[_paragraph] = "paragraph"

# The ids that Rule 11's own labels give: (a), (b), (b)(1) to (b)(4).
LABELLED_IDS = {"a": "(a)", "b": "(b)", "b_1": "(b)(1)", "b_2": "(b)(2)", "b_3": "(b)(3)", "b_4": "(b)(4)"}

# The paragraphs whose items are numbered by the paper's author.
NUMBERED = {"LegalContentionParagraph", "SupportedParagraph", "IdentifiedParagraph", "WarrantedDenialParagraph", "BeliefDenialParagraph"}

# The provision that a node stands under, for the message about anything inside it.
NODE_PROVISION = {
    "Identity": "a.s1.paper", "IdentityParagraph": "b.lead.presenting", "SignedPart": "a.s1.signed", "UnsignedPart": "a.s4.unsigned", "SignerParagraph": "a.s1.signed",
    "SignedParagraph": "a.s1.signed", "UnsignedParagraph": "a.s4.unsigned", "VerificationParagraph": "a.s3", "RepresentationsPart": "b.caption",
    "PurposeSection": "b.1.purpose", "PurposeParagraph": "b.1.purpose", "LegalContentionsSection": "b.2.contentions", "LegalContentionParagraph": "b.2.existing",
    "FactualContentionsSection": "b.3.contentions", "SupportedSubsection": "b.3.support", "SupportedParagraph": "b.3.support", "IdentifiedSubsection": "b.3.identified",
    "IdentifiedParagraph": "b.3.identified", "DenialsSection": "b.4.denials", "NoDenialsParagraph": "b.4.denials", "WarrantedDenialsSubsection": "b.4.warranted",
    "WarrantedDenialParagraph": "b.4.warranted", "BeliefDenialsSubsection": "b.4.identified", "BeliefDenialParagraph": "b.4.belief",
}

_I = r"[A-Za-z0-9][A-Za-z0-9._-]*"
_N = r"[1-9][0-9]*"
PAPER_FORMS = {
    "title": r"title", "court": r"court", "proponent": r"proponent", "matter": r"matter", "date": r"date", "purpose": r"purpose", "denials": r"denials",
    "affidavit": r"affidavit/(?:declarant|text)", "signature": r"signature/(?:date|digest)",
    "signer": r"signer\[%s\]/(?:name|contact/(?:address|email|telephone))" % _N,
}
PARAGRAPH_FORMS = {
    "text": r"text", "heading": r"heading", "denies": r"denies", "source": r"source",
    "authorities": r"warrant\[%s\]/authorities/%s" % (_N, _I), "argument": r"warrant\[%s\]/argument" % _N, "anchors": r"warrant\[%s\]/anchors/%s" % (_N, _I),
    "support": r"support/%s" % _I, "identification": r"identification\[%s\]/(?:what|why|plan)" % _N, "denial-identification": r"identification/what",
}
# The forms of origin that the spans of each kind of node may have.
ORIGINS_IN = {
    "Identity": ("title",), "IdentityParagraph": ("court", "proponent", "matter", "date"), "SignerParagraph": ("signer",), "SignedParagraph": ("signature",),
    "VerificationParagraph": ("affidavit",), "PurposeParagraph": ("purpose",), "NoDenialsParagraph": ("denials",),
    "LegalContentionParagraph": ("text", "heading", "authorities", "argument", "anchors"),
    "SupportedParagraph": ("text", "support", "identification"), "IdentifiedParagraph": ("text", "identification", "source"),
    "WarrantedDenialParagraph": ("denies", "support"), "BeliefDenialParagraph": ("denies", "denial-identification"),
}

ALLOWED_ATTRIBUTES = {
    "article": {"data-type", "data-state", "data-id"}, "section": {"data-level", "data-type", "data-id"}, "p": {"data-type"}, "clause": {"data-level"},
    "rule": {"class", "data-words", "data-provision"}, "content": {"class", "data-origin"}, "datum": {"class", "data-origin", "data-link"},
    "numeral": {"class"}, "punctuation": {"class"},
}
for _h in ("h1", "h2", "h3", "h4", "h5"):
    ALLOWED_ATTRIBUTES[_h] = set()


def compile_model(spec):
    """'A B? (C|D)*' as a regular expression over a string of words each followed by a space."""
    out = []
    for token in re.findall(r"[A-Za-z]+|[()|?*+]", spec):
        out.append("(?:%s )" % token if token[0].isalpha() else token)
    return re.compile("".join(out) + r"\Z")


NODE_RE = {k: compile_model(v) for k, v in NODE_MODELS.items()}
PARAGRAPH_RE = {k: compile_model(v) for k, v in PARAGRAPH_MODELS.items()}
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
        root = tree.getroot()
        article = self.envelope(root)
        if article is not None:
            self.elements_and_text(article)
            self.spans(article)
            self.identifiers(article)
            self.structure(article)
            self.identity(article)
            self.origins(article)
            self.numbers(article)
            self.subdivision_a(article)
            self.subdivision_b(article)
            self.binding(article)
            if markdown is not None:
                self.markdown(article, markdown)
        return self.found

    # ------------------------------------------------------------------ the envelope

    def envelope(self, root):
        if root.tag != q("html"):
            self.fail("envelope", "t.title", "the document is not an XHTML html element: %s" % root.tag)
            return None
        head, body = kids(root, "head"), kids(root, "body")
        if len(head) != 1 or len(body) != 1:
            self.fail("envelope", "t.title", "the document does not have one head and one body")
            return None
        h = head[0]
        names = [etree.QName(c).localname for c in kids(h)]
        if names != ["meta", "title", "style"]:
            self.fail("envelope", "t.title", "the head holds %s, not meta, title and style, in that order" % names, h)
        articles = kids(body[0], "article")
        if len(articles) != 1 or len(kids(body[0])) != 1:
            self.fail("envelope", "t.title", "the body does not hold exactly one article, the document", body[0])
            return None
        article = articles[0]
        if article.get("data-type") != "Document":
            self.fail("envelope", "t.title", "the article's data-type is %r, not 'Document'" % article.get("data-type"), article)
        if article.get("data-state") not in ("signed", "unsigned"):
            self.fail("state", "a.s4.unsigned", "the article's data-state is %r, not 'signed' or 'unsigned'" % article.get("data-state"), article)
        if not ID_RE.match(article.get("data-id") or ""):
            self.fail("ids", "t.title", "the article's data-id is not an identifier: %r" % article.get("data-id"), article)
        titles, h1s = kids(h, "title"), article.xpath("h:section[1]/h:h1", namespaces={"h": XH})
        if titles and h1s and text_of(titles[0]) != text_of(h1s[0]):
            self.fail("envelope", "a.s1.paper", "the title in the head, %r, is not the title of the paper, %r" % (text_of(titles[0])[:50], text_of(h1s[0])[:50]), h)
        return article

    # ------------------------------------------------------------------ elements, text and white space

    def elements_and_text(self, article):
        """No text outside spans, no white space added, and nothing but the elements of the format."""
        for el in article.iter():
            if not is_element(el):
                self.fail("text-outside", self.provision_of(el.getparent()), "markup that is not an element (a comment or an instruction) inside the document", el.getparent())
                continue
            kind = self.kind_of(el)
            if kind is None:
                self.fail("elements", self.provision_of(el), "an element that the format does not have: %s" % etree.QName(el).localname, el)
                continue
            allowed = ALLOWED_ATTRIBUTES[kind]
            extra = sorted(set(el.attrib) - allowed)
            if extra:
                self.fail("elements", self.provision_of(el), "the %s has attributes that the format does not give it: %s" % (kind, ", ".join(extra)), el)
            if kind in ("article", "section"):
                self.only_white_space(el)
                for c in kids(el):
                    if c.tag not in (q("section"), q("p")) and not re.fullmatch("h[1-5]", etree.QName(c).localname):
                        self.fail("elements", self.provision_of(el), "a %s holds a %s" % (kind, etree.QName(c).localname), el)
            elif kind in ("p", "clause") or kind.startswith("h"):
                self.no_text_at_all(el, kind)
                for c in kids(el):
                    if self.kind_of(c) not in (("clause",) if kind == "p" else ("rule", "content", "datum", "numeral", "punctuation")):
                        self.fail("elements", self.provision_of(el), "a %s holds a %s, not %s" % (kind, self.kind_of(c) or etree.QName(c).localname,
                                  "clauses" if kind == "p" else "spans"), el)
            else:
                if len(el):
                    self.fail("elements", self.provision_of(el), "a %s span holds an element; a span holds text and nothing else" % kind, el)
                if not (el.text or ""):
                    self.fail("rule-span" if kind == "rule" else "elements", self.provision_of(el), "a %s span is empty" % kind, el)

    def kind_of(self, el):
        name = etree.QName(el).localname if el.tag.startswith("{" + XH + "}") else None
        if name in ("article", "section", "p", "h1", "h2", "h3", "h4", "h5"):
            return name
        if name == "span":
            if el.get("data-level") == "clause" and el.get("class") is None:
                return "clause"
            if el.get("class") in ("rule", "content", "datum", "numeral", "punctuation") and el.get("data-level") is None:
                return el.get("class")
        return None

    def only_white_space(self, el):
        """Between the blocks of a node, white space may stand; text may not."""
        for chunk, owner in [(el.text, el)] + [(c.tail, c) for c in kids(el)]:
            if chunk and chunk.strip():
                self.fail("text-outside", self.provision_of(el), "text outside a span, in a %s: %r" % (self.kind_of(el), chunk.strip()[:40]), owner)

    def no_text_at_all(self, el, kind):
        """A paragraph's sentence, a clause and a heading hold elements, and not even white space: the text is what the spans say."""
        for chunk, owner in [(el.text, el)] + [(c.tail, c) for c in kids(el)]:
            if chunk:
                if chunk.strip():
                    self.fail("text-outside", self.provision_of(el), "text outside a span, in a %s: %r" % (kind, chunk.strip()[:40]), owner)
                else:
                    self.fail("whitespace", self.provision_of(el), "white space was added inside a %s" % kind, owner)

    # ------------------------------------------------------------------ spans

    def spans(self, article):
        for el in article.iter(q("span")):
            kind = self.kind_of(el)
            if kind is None:
                self.fail("elements", self.provision_of(el), "a span that is neither a clause nor of one of the five classes: class=%r" % el.get("class"), el)
                continue
            if kind == "clause":
                continue
            text = el.text or ""
            if kind == "rule":
                self.rule_span(el, text)
            elif kind == "numeral":
                if text != text.strip():
                    self.fail("whitespace", self.provision_of(el), "white space was added to the numeral %r" % text, el)
                elif not NUMERAL_RE.match(text):
                    self.fail("numeral", self.provision_of(el), "%r is not a subdivision label such as (b)(2) or an item number such as 7." % text, el)
            elif kind == "punctuation":
                if not text or not set(text) <= PUNCTUATION_CHARS or "  " in text:
                    self.fail("whitespace" if text.strip() == "" or "  " in text else "elements", self.provision_of(el),
                              "%r is not punctuation with single spaces" % text, el)
            else:
                if kind == "content" and not text.strip():
                    self.fail("elements", self.provision_of(el), "a content span with no text", el)
                if not el.get("data-origin"):
                    self.fail("origin", self.provision_of(el), "a %s span has no data-origin" % kind, el)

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

    # ------------------------------------------------------------------ identifiers and the shape of the tree

    def identifiers(self, article):
        seen = {}
        for el in [article] + article.xpath(".//h:section", namespaces={"h": XH}):
            i = el.get("data-id")
            if not i or not ID_RE.match(i):
                self.fail("ids", self.provision_of(el), "%r is not an identifier" % i, el)
            elif i in seen:
                self.fail("ids", self.provision_of(el), "the id %r is used twice in the document" % i, el)
            seen[i] = el

    def structure(self, article):
        """Each node holds what its kind holds, in the order that the rule gives; levels and headings are those of the format."""
        sections = kids(article, "section")
        expected = ("identity", "a", "b")
        got = tuple(s.get("data-id") for s in sections)
        if got != expected:
            self.fail("order", "a.caption", "after the identity come subdivision (a) and then subdivision (b); the document's sections are %s" % list(got), article)
        else:
            if sections[0].get("data-type") != "Identity" or sections[2].get("data-type") != "RepresentationsPart":
                self.fail("order", "a.caption", "the first section is not the identity or the third is not subdivision (b)", article)
        for s in sections:
            self.node(s, parent_level="document")

    def node(self, el, parent_level):
        kind, level = el.get("data-type"), el.get("data-level")
        if kind not in LEVELS:
            self.fail("order", self.provision_of(el.getparent()), "%r is not a kind of node of a document" % kind, el)
            return
        if level != LEVELS[kind]:
            self.fail("order", NODE_PROVISION.get(kind, "t.title"), "a %s is at the level %r, not %r" % (kind, level, LEVELS[kind]), el)
        children, sentences = kids(el, "section"), kids(el, "p")
        if level == "paragraph":
            if children:
                self.fail("sentence-place", NODE_PROVISION.get(kind, "t.title"), "a paragraph holds sections; a paragraph holds sentences", el)
            self.paragraph(el, kind, sentences)
        else:
            if sentences:
                self.fail("sentence-place", NODE_PROVISION.get(kind, "t.title"), "a %s holds sentences; only a paragraph holds sentences" % level, el)
            words = "".join("%s " % c.get("data-type") for c in children)
            model = NODE_RE.get(kind)
            if model is not None and not model.match(words):
                self.fail("order", NODE_PROVISION.get(kind, "t.title"), "a %s holds %s; the rule's order is: %s" % (kind, [c.get("data-type") for c in children], NODE_MODELS[kind]), el)
            for c in children:
                self.node(c, level)
        self.heading(el, kind, level, parent_level)

    def paragraph(self, el, kind, sentences):
        words = "".join("%s " % s.get("data-type") for s in sentences)
        model = PARAGRAPH_RE.get(kind)
        if model is not None and not model.match(words):
            self.fail("order", NODE_PROVISION.get(kind, "t.title"), "a %s holds the sentences %s; its sentences are: %s" % (kind, [s.get("data-type") for s in sentences], PARAGRAPH_MODELS[kind]), el)

    def heading(self, el, kind, level, parent_level):
        headings = [c for c in kids(el) if re.fullmatch("h[1-5]", etree.QName(c).localname)]
        first_child = kids(el)[0] if kids(el) else None
        provision = NODE_PROVISION.get(kind, "t.title")
        want = {"section": 1 if parent_level == "document" else 3, "part": 2, "subsection": 4, "paragraph": 5 if parent_level == "subsection" else 4}.get(level)
        needs = level != "paragraph" or kind in NUMBERED
        if not headings:
            if needs:
                self.fail("heading", provision, "a %s has no heading" % kind, el)
            return
        if not needs:
            self.fail("heading", provision, "a %s has a heading; the paragraphs that have headings are the numbered ones" % kind, el)
        if len(headings) > 1 or headings[0] is not first_child:
            self.fail("heading", provision, "a heading is one element, and the first in its node", el)
        h = headings[0]
        if want is not None and etree.QName(h).localname != "h%d" % want:
            self.fail("heading", provision, "the heading of a %s in a %s is h%d, not %s" % (kind, parent_level, want, etree.QName(h).localname), h)
        self.heading_spans(el, kind, h)

    def heading_spans(self, el, kind, h):
        """The captions of Rule 11 and its numerals: (a) Signature, (b) Representations to the Court, (b)(1) to (b)(4), and the items."""
        spans = kids(h)
        classes = [s.get("class") for s in spans]
        text = text_of(h)
        i = el.get("data-id")
        if i in LABELLED_IDS:
            caption = {"a": ("a.caption", "Signature"), "b": ("b.caption", "Representations to the Court"), "b_1": ("b.1.purpose", "Improper purpose"),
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

    # ------------------------------------------------------------------ the identity

    def identity(self, article):
        """The paper says what it is (a pleading, written motion, or other paper) and to what court it is presented (Rule 11(a) and the lead-in of (b))."""
        for para in article.xpath(".//h:section[@data-type='IdentityParagraph']", namespaces={"h": XH}):
            sentences = kids(para, "p")
            if len(sentences) >= 2:
                if text_of(sentences[0]) not in ("Pleading.", "Written motion.", "Other paper."):
                    self.fail("order", "a.s1.paper", "the paper is a pleading, a written motion, or another paper, and its first sentence says which; this one says %r" % text_of(sentences[0])[:40], sentences[0])
                if self.label(sentences[1]) != "The court" or not self.data_with(sentences[1], "court"):
                    self.fail("order", "b.lead.presenting", "the paper is presented to a court, and its second sentence, labelled 'The court', says which", sentences[1])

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

    # ------------------------------------------------------------------ the sentences, by their labels

    @staticmethod
    def label(p):
        """The label of a sentence: the text of its first clause, less its colon, if that clause begins with the rule's words and ends in a colon."""
        clauses = kids(p)
        if not clauses:
            return None
        first = clauses[0]
        spans = kids(first)
        if spans and spans[0].get("class") == "rule" and text_of(first).endswith(":"):
            return text_of(first)[:-1]
        return None

    @staticmethod
    def has_word(p, words):
        return any(s.get("class") == "rule" and s.text == words for s in p.iter(q("span")))

    @staticmethod
    def data_with(p, form):
        rx = re.compile(form + r"\Z")
        return [s for s in p.iter(q("span")) if s.get("class") == "datum" and rx.match((s.get("data-origin") or "").partition("/")[2])]

    @staticmethod
    def spans_with(p, cls, form):
        rx = re.compile(form + r"\Z")
        return [s for s in p.iter(q("span")) if s.get("class") == cls and rx.match((s.get("data-origin") or "").partition("/")[2])]

    # ------------------------------------------------------------------ subdivision (a)

    def subdivision_a(self, article):
        state = article.get("data-state")
        sections = kids(article, "section")
        if len(sections) < 2 or sections[1].get("data-id") != "a":
            return
        a = sections[1]
        kind = a.get("data-type")
        implied = {"SignedPart": "signed", "UnsignedPart": "unsigned"}.get(kind)
        paragraphs = kids(a, "section")
        sentences = [p for para in paragraphs for p in kids(para, "p")]
        has_unsigned = any(text_of(p) == "Unsigned." and self.has_word(p, "Unsigned") for p in sentences)
        has_signed = any(self.label(p) == "Signed" for p in sentences)
        signers = [para for para in paragraphs if para.get("data-type") == "SignerParagraph"]
        present = "signed" if (signers or has_signed) and not has_unsigned else "unsigned" if has_unsigned and not signers and not has_signed else None
        if state != implied:
            self.fail("state", "a.s4.unsigned", "the document says it is %s but the signature part is a %s" % (state, kind), a)
        if present is None:
            self.fail("state", "a.s4.unsigned", "subdivision (a) has %s, which is neither an unsigned paper's nor a signed paper's" %
                      ", ".join(x for x, ok in (("the Unsigned. sentence", has_unsigned), ("a signer paragraph", bool(signers)), ("a Signed: sentence", has_signed)) if ok), a)
        elif present != state:
            self.fail("state", "a.s4.unsigned", "the document says it is %s but subdivision (a) is that of a %s paper" % (state, present), a)
        if state == "unsigned":
            self.unsigned(a, paragraphs, signers, has_unsigned, has_signed)
        elif state == "signed":
            self.signed(a, paragraphs, signers, has_unsigned)
        for para in paragraphs:
            if para.get("data-type") == "VerificationParagraph":
                self.verification(para)

    def unsigned(self, a, paragraphs, signers, has_unsigned, has_signed):
        if not has_unsigned:
            self.fail("unsigned", "a.s4.unsigned", "an unsigned paper has the sentence 'Unsigned.'; subdivision (a) does not", a)
        for s in signers:
            self.fail("unsigned", "a.s1.signed", "an unsigned paper has no signer paragraph", s)
        if has_signed:
            self.fail("unsigned", "a.s1.signed", "an unsigned paper has no 'Signed:' sentence", a)
        for para in paragraphs:
            if para.get("data-type") == "UnsignedParagraph":
                contact = [p for p in kids(para, "p") if self.label(p) == "Address, e-mail address, and telephone number"]
                if not contact or any(self.data_with(p, ".*") for p in contact):
                    self.fail("unsigned", "a.s2", "the unsigned paper has the slot for the signer's address, e-mail address, and telephone number, and the slot is empty", para)

    def signed(self, a, paragraphs, signers, has_unsigned):
        if has_unsigned:
            self.fail("signed", "a.s4.unsigned", "a signed paper does not have the sentence 'Unsigned.'", a)
        if not signers:
            self.fail("signed", "a.s1.signed", "a signed paper has at least one signer paragraph, signed by an attorney of record or by a party personally", a)
        for index, para in enumerate(signers, 1):
            self.signer(para, index)
        signed = [p for p in paragraphs if p.get("data-type") == "SignedParagraph"]
        if len(signed) != 1:
            self.fail("signed", "a.s1.signed", "a signed paper has one paragraph that says it is signed; this one has %d" % len(signed), a)
        for para in signed:
            for p in kids(para, "p"):
                if self.label(p) != "Signed":
                    self.fail("signed", "a.s1.signed", "the signed paragraph holds a sentence that is not labelled 'Signed'", p)
                    continue
                if len(self.spans_with(p, "datum", r"signature/date")) != 1:
                    self.fail("signed", "a.s1.signed", "the 'Signed:' sentence has the date of the signature once", p)
                digest = self.spans_with(p, "datum", r"signature/digest")
                if len(digest) != 1 or not DIGEST_RE.match(digest[0].text or ""):
                    self.fail("digest", "a.s1.signed", "the 'Signed:' sentence has the digest of the signed content once, as sha256: and 64 hexadecimal digits", p)

    def signer(self, para, index):
        sentences = kids(para, "p")
        capacity = [s for p in sentences for s in p.iter(q("span")) if s.get("class") == "rule" and s.text in ("attorney of record", "unrepresented party")]
        if len(capacity) != 1:
            self.fail("signed", "a.s1.signed", "a signer says in what capacity the signer signs, as 'attorney of record' or 'unrepresented party', once", para)
        else:
            expected = {"attorney of record": "a.s1.signed", "unrepresented party": "b.lead.certifier"}[capacity[0].text]
            if capacity[0].get("data-provision") != expected:
                self.fail("signed", expected, "the words %r are those of provision %s" % (capacity[0].text, expected), capacity[0])
        names = [s for p in sentences for s in self.data_with(p, r"signer\[%s\]/name" % _N)]
        if len(names) != 1:
            self.fail("signed", "a.s1.signed", "a signer paragraph names its signer once", para)
        contact = [p for p in sentences if self.label(p) == "Address, e-mail address, and telephone number"]
        if len(contact) != 1:
            self.fail("signed", "a.s2", "the paper must state the signer's address, e-mail address, and telephone number, in one sentence of the signer's paragraph", para)
            return
        for what in ("address", "email", "telephone"):
            found = self.data_with(contact[0], r"signer\[%s\]/contact/%s" % (_N, what))
            if len(found) != 1 or not (found[0].text or "").strip():
                self.fail("signed", "a.s2", "the paper must state the signer's %s, once" % {"email": "e-mail address"}.get(what, what), contact[0])
            elif what == "email" and "@" not in found[0].text:
                self.fail("signed", "a.s2", "the signer's e-mail address %r is not an e-mail address" % found[0].text, found[0])
        for s in names:
            if not re.search(r"signer\[%d\]/" % index, s.get("data-origin")):
                self.fail("signed", "a.s1.signed", "signers are numbered in order: this is signer %d and the origin is %r" % (index, s.get("data-origin")), s)

    def verification(self, para):
        sentences = kids(para, "p")
        if not any(self.label(p) == "Affidavit" and self.has_word(p, "Affidavit") for p in sentences):
            self.fail("affidavit", "a.s3", "a paragraph of verification has a sentence labelled 'Affidavit'", para)
        else:
            for p in sentences:
                if self.label(p) == "Affidavit" and not (self.data_with(p, "affidavit/declarant") and self.spans_with(p, "content", "affidavit/text")):
                    self.fail("affidavit", "a.s3", "the affidavit names who declares and what is declared", p)

    # ------------------------------------------------------------------ subdivision (b)

    def subdivision_b(self, article):
        sections = kids(article, "section")
        if len(sections) < 3 or sections[2].get("data-id") != "b":
            return
        b = sections[2]
        children = kids(b, "section")
        order = ("b_1", "b_2", "b_3", "b_4")
        if tuple(c.get("data-id") for c in children) != order:
            self.fail("order", "b.caption", "subdivision (b) has paragraphs (1) to (4), in that order; this one has %s" % [c.get("data-id") for c in children], b)
        by_id = {c.get("data-id"): c for c in children}
        if "b_1" in by_id:
            self.purpose(by_id["b_1"])
        if "b_2" in by_id:
            self.legal(by_id["b_2"], article.get("data-id"))
        if "b_3" in by_id:
            self.factual(by_id["b_3"])
        if "b_4" in by_id:
            self.denials(by_id["b_4"])
        for p in article.iter(q("p")):
            parent = p.getparent()
            if parent is None or parent.tag != q("section") or parent.get("data-level") != "paragraph":
                self.fail("sentence-place", "b.caption", "a sentence is in a paragraph, and this one is not", p)

    def purpose(self, section):
        paragraphs = kids(section, "section")
        for para in paragraphs:
            sentences = kids(para, "p")
            if len(sentences) != 1 or not self.spans_with(sentences[0], "content", "purpose"):
                self.fail("purpose", "b.1.purpose", "the purpose is stated in one sentence, the signer's own words", para)

    def legal(self, section, document_id):
        for para in kids(section, "section"):
            if para.get("data-type") != "LegalContentionParagraph":
                self.fail("warrant", "b.2.contentions", "a paragraph of (b)(2) holds a legal contention, and this is a %s" % para.get("data-type"), para)
                continue
            sentences = kids(para, "p")
            first = sentences[0] if sentences else None
            if first is None or not self.spans_with(first, "content", "text"):
                self.fail("warrant", "b.2.contentions", "a legal contention begins with the contention, in the author's words", para)
            warrants = [p for p in sentences if self.label(p) == "Warranted by" and self.has_word(p, "Warranted by")]
            if not warrants:
                self.fail("warrant", "b.2.existing", "the legal contention %s has no sentence labelled 'Warranted by': the contentions are warranted by existing law or by a nonfrivolous argument" % para.get("data-id"), para)
            expected = 0
            for p in sentences:
                if p in warrants:
                    expected += 1
                    existing = self.has_word(p, "existing law")
                    if existing:
                        names = self.data_with(p, r"warrant\[%d\]/authorities/%s" % (expected, _I))
                        if not names:
                            self.fail("authority", "b.2.existing", "a warrant by existing law names at least one authority", p)
                    else:
                        if not self.spans_with(p, "content", r"warrant\[%d\]/argument" % expected):
                            self.fail("warrant", "b.2.argument", "a warrant by a nonfrivolous argument states the argument", p)
                elif self.label(p) == "Existing law":
                    if not self.data_with(p, r"warrant\[%d\]/anchors/%s" % (expected, _I)):
                        self.fail("authority", "b.2.existing", "the existing law that an argument builds on is named", p)

    def factual(self, section):
        subsections = kids(section, "section")
        words = [text_of(kids(s)[0]) if kids(s) and re.fullmatch("h[1-5]", etree.QName(kids(s)[0]).localname) else None for s in subsections]
        wanted = ["Evidentiary support", "Specifically so identified"]
        seq = [w for w in words if w]
        if seq not in ([], wanted[:1], wanted[1:], wanted):
            self.fail("order", "b.3.identified", "the factual contentions are under 'Evidentiary support' and then under 'Specifically so identified'; this section's subsections are %s" % words, section)
        for sub, w in zip(subsections, words):
            for para in kids(sub, "section"):
                sentences = kids(para, "p")
                support = [p for p in sentences if self.label(p) == "Evidentiary support"]
                if w == "Evidentiary support":
                    if not support:
                        self.fail("support", "b.3.support", "the factual contention %s is under 'Evidentiary support' and has no 'Evidentiary support:' sentence" % para.get("data-id"), para)
                    for p in support:
                        if not self.data_with(p, r"support/%s" % _I):
                            self.fail("support", "b.3.support", "the 'Evidentiary support:' sentence names at least one item of evidence", p)
                    if para.get("data-type") != "SupportedParagraph":
                        self.fail("support", "b.3.support", "a paragraph under 'Evidentiary support' is a SupportedParagraph, and this is a %s" % para.get("data-type"), para)
                elif w == "Specifically so identified":
                    for p in support:
                        self.fail("identified", "b.3.identified", "a factual contention specifically so identified has no 'Evidentiary support:' sentence: its support is anticipated, not evidenced", p)
                    if para.get("data-type") != "IdentifiedParagraph":
                        self.fail("identified", "b.3.identified", "a paragraph under 'Specifically so identified' is an IdentifiedParagraph, and this is a %s" % para.get("data-type"), para)

    def denials(self, section):
        for sub in kids(section, "section"):
            kind = sub.get("data-type")
            headings = [c for c in kids(sub) if re.fullmatch("h[1-5]", etree.QName(c).localname)]
            w = text_of(headings[0]) if headings else None
            if kind == "NoDenialsParagraph":
                continue
            if sub.get("data-level") != "subsection":
                continue
            for para in kids(sub, "section"):
                sentences = kids(para, "p")
                warranted = [p for p in sentences if self.label(p) == "Warranted on the evidence"]
                belief = [p for p in sentences if (self.label(p) or "").startswith("Reasonably based on belief or a lack of information")]
                if w == "Warranted on the evidence":
                    if not warranted:
                        self.fail("denial", "b.4.warranted", "the denial %s is under 'Warranted on the evidence' and has no 'Warranted on the evidence:' sentence" % para.get("data-id"), para)
                    for p in warranted:
                        if not self.data_with(p, r"support/%s" % _I):
                            self.fail("denial", "b.4.warranted", "the 'Warranted on the evidence:' sentence names at least one item of evidence", p)
                    for p in belief:
                        self.fail("denial", "b.4.warranted", "a denial warranted on the evidence is not also based on belief or a lack of information", p)
                elif w == "Specifically so identified":
                    if not belief:
                        self.fail("denial", "b.4.belief", "the denial %s is under 'Specifically so identified' and has no sentence saying it is reasonably based on belief or a lack of information" % para.get("data-id"), para)
                    for p in belief:
                        if self.label(p) != "Reasonably based on belief or a lack of information, specifically so identified" or not self.spans_with(p, "content", "identification/what"):
                            self.fail("denial", "b.4.belief", "the belief sentence says that the denial is reasonably based on belief or a lack of information, specifically so identified, and says what is identified", p)
                    for p in warranted:
                        self.fail("denial", "b.4.belief", "a denial specifically so identified has no 'Warranted on the evidence:' sentence", p)
                else:
                    self.fail("denial", "b.4.denials", "a denial is under 'Warranted on the evidence' or under 'Specifically so identified'; this one is under %r" % w, para)
        kinds = [c.get("data-type") for c in kids(section, "section")]
        if "NoDenialsParagraph" in kinds and len(kinds) > 1:
            self.fail("denial", "b.4.denials", "a paper that states that it has no denials does not also list denials", section)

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
        """The Markdown rendition says what the XHTML says: the same headings, at the same levels, and the same sentences, in the same order, and nothing else."""
        units = []

        def walk(node):
            heading = next((c for c in kids(node) if re.fullmatch("h[1-5]", etree.QName(c).localname)), None)
            numeral_only = heading is not None and [s.get("class") for s in kids(heading)] == ["numeral"] and node.get("data-level") == "paragraph"
            if heading is not None and not numeral_only:
                units.append(("#" * int(etree.QName(heading).localname[1]) + " " + text_of(heading), heading))
            for p in kids(node, "p"):
                units.append((text_of(p), p))
            for c in kids(node, "section"):
                walk(c)

        for s in kids(article, "section"):
            walk(s)
        flat = re.sub(r"\s+", " ", md).strip()
        cursor = 0
        for unit, el in units:
            u = re.sub(r"\s+", " ", unit).strip()
            at = flat.find(u, cursor)
            if at < 0:
                self.fail("markdown", self.provision_of(el), "the Markdown rendition does not have, in order, the text %r" % u[:60], el)
                continue
            gap = flat[cursor:at]
            if not re.fullmatch(r"\s*(?:\*\*[0-9]+\.\*\*\s*)?", gap):
                self.fail("markdown", self.provision_of(el), "the Markdown rendition has text that the document does not have: %r" % gap.strip()[:60], el)
            cursor = at + len(u)
        if flat[cursor:].strip():
            self.fail("markdown", "t.title", "the Markdown rendition ends with text that the document does not have: %r" % flat[cursor:].strip()[:60])


# ---------------------------------------------------------------------------------------------------------------------------- the four oracles

Verdict = namedtuple("Verdict", "rejected codes messages")


class Oracles:
    """The four oracles, loaded once: the grammar (read by lxml and by xmllint), the Schematron, and the assertions of this file."""

    def __init__(self, rule_path=DEFAULT_RULE, outline_path=DEFAULT_OUTLINE, rng_path=DEFAULT_RNG, sch_path=DEFAULT_SCH, want=ORACLES):
        self.rule = Rule(rule_path, outline_path)
        self.rng_path, self.sch_path = rng_path, sch_path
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
            verdicts["schematron"] = Verdict(not ok, codes, messages)
        if "structure" in self.want:
            checker = Checker(self.rule)
            found = checker.check(tree, markdown)
            verdicts["structure"] = Verdict(bool(found), tuple(sorted({v.code for v in found})), tuple(render_violation(self.rule, v) for v in found))
        return verdicts


# ---------------------------------------------------------------------------------------------------------------------------- the data that the Schematron embeds
# XPath 1.0 cannot read a file, so tools/rule11-xhtml.sch holds a copy of the rule's text and of the outline's phrases. The copy is checked against the files.

SCH = "http://purl.oclc.org/dsdl/schematron"


def xpath_literal(s):
    """A string as an XPath 1.0 literal that can stand in an XML attribute delimited by apostrophes (an apostrophe in the text is written as &apos; there)."""
    if '"' in s:
        raise SetupError("the text has a quotation mark, which this oracle does not embed: " + s[:40])
    return '"%s"' % s


def schematron_data(rule):
    """The pieces of the Schematron that are copied from the rule and its outline: the rule text, the ids, and one pattern for each phrase of the outline."""
    out = ["<sch:let name=\"rule\" value='%s'/>" % xpath_literal(rule.text).replace("'", "&apos;"),
           "<sch:let name=\"provisions\" value='%s'/>" % xpath_literal(" " + " ".join(rule.phrases) + " ")]
    for pid, phrase in rule.phrases.items():
        out.append("<sch:pattern is-a=\"outline-phrase\" id=\"phrase-%s\"><sch:param name=\"provisionid\" value=\"%s\"/><sch:param name=\"citation\" value=\"%s\"/>"
                   "<sch:param name=\"phrasetext\" value='%s'/></sch:pattern>" % (pid.replace(".", "-"), pid, rule.cite(pid), xpath_literal(phrase).replace("'", "&apos;")))
    return "\n".join(out)


def check_schematron_data(rule, sch_path):
    """Whether the copy of the rule and of the outline in the Schematron is what the files say. Returns the list of differences."""
    doc = etree.parse(sch_path)
    ns = {"sch": SCH}
    problems = []
    lets = {e.get("name"): e.get("value") for e in doc.xpath("/sch:schema/sch:let", namespaces=ns)}
    if lets.get("rule") != xpath_literal(rule.text):
        problems.append("the text of the rule that the Schematron holds is not the text of sources/frcp11.txt")
    if lets.get("provisions") != xpath_literal(" " + " ".join(rule.phrases) + " "):
        problems.append("the ids of the provisions that the Schematron holds are not those of spec/rule11-outline.tsv")
    held = {}
    for p in doc.xpath("//sch:pattern[@is-a='outline-phrase']", namespaces=ns):
        params = {x.get("name"): x.get("value") for x in p.xpath("sch:param", namespaces=ns)}
        held[params.get("provisionid")] = (params.get("phrasetext"), params.get("citation"))
    for pid, phrase in rule.phrases.items():
        if held.get(pid) != (xpath_literal(phrase), rule.cite(pid)):
            problems.append("the phrase of provision %s that the Schematron holds is not the outline's" % pid)
    for pid in held:
        if pid not in rule.phrases:
            problems.append("the Schematron holds a provision that the outline does not have: %s" % pid)
    for assertion in doc.xpath("//sch:assert", namespaces=ns):
        message = "".join(assertion.itertext()).strip()
        if not (message.startswith("Rule 11") or message.startswith("$citation")):
            problems.append("the message of the assertion %s does not begin by citing a provision of Rule 11: %s" % (assertion.get("id") or "(abstract)", message[:50]))
    return problems


# ---------------------------------------------------------------------------------------------------------------------------- command line

def main(argv=None):
    ap = argparse.ArgumentParser(description="Does an XHTML document have the structure that Rule 11 specifies, and reflect the state of the paper?")
    ap.add_argument("files", nargs="*", help="XHTML documents")
    ap.add_argument("--all", action="store_true", help="also run the RELAX NG grammar (lxml and xmllint) and the Schematron")
    ap.add_argument("--rule", default=DEFAULT_RULE)
    ap.add_argument("--outline", default=DEFAULT_OUTLINE)
    ap.add_argument("--rng", default=DEFAULT_RNG)
    ap.add_argument("--sch", default=DEFAULT_SCH)
    ap.add_argument("--markdown", help="a Markdown rendition to check against the (single) document; by default the .md beside each .xhtml, if there is one")
    ap.add_argument("--notes", action="store_true", help="also print the notes: things the oracle believes are wrong but that the format does not forbid")
    ap.add_argument("--check-schematron", action="store_true", help="check that the rule text and the outline phrases that the Schematron embeds are those of the files")
    ap.add_argument("--print-schematron-data", action="store_true", help="print the pieces of the Schematron that are copied from the rule and its outline")
    args = ap.parse_args(argv)
    try:
        if args.print_schematron_data or args.check_schematron:
            rule = Rule(args.rule, args.outline)
            if args.print_schematron_data:
                print(schematron_data(rule))
                return 0
            problems = check_schematron_data(rule, args.sch)
            for p in problems:
                print("DIFFERS: " + p)
            print("the Schematron's copy of the rule and its outline: %s" % ("the same as the files" if not problems else "%d difference(s)" % len(problems)))
            return 1 if problems else 0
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
