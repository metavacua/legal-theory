"""Mutation harness for the oracles that check a generated Rule 11 document.

Usage: python3 -I tools/mutate.py [--controls DIR] [--report FILE] [--seed N] [--per-mutation N | --all-controls] [--only NAME] [--list] [--require-all-oracles] [--write-mutants DIR]

The oracles are four implementations of two ideas (see tools/README.md): Oracle 1, the RELAX NG grammar generated from the Java types, read by lxml and by
xmllint; and Oracle 2, assertions written by hand from the text of the rule, as ISO Schematron and as Python. The harness shows that they can see what they
should see. It takes the control documents (the XHTML that the composer and the renderer make of the test fixtures), checks that every oracle accepts each,
and then applies seeded structural mutations to copies of them with lxml. A mutation is a defect that a document could have: a dropped warrant sentence, a
paragraph in the wrong subsection, a signer added to an unsigned paper, a digest that does not bind the content.

Each mutation DECLARES the oracles that must reject it, the oracles that cannot see it (with the reason: the grammar cannot see a wrong word, nothing but
Python can compute a SHA-256), and the codes of the violations that the rejecting oracles must report, so that a document is not "rejected" for an accidental
reason. The harness fails (exit status 1) if a control is rejected by any oracle, if a mutation is accepted by every oracle, if an oracle that a mutation
declares does not reject it, or if it rejects it for another reason than the declared one. A few VALID variants (white space between blocks moved,
attributes reordered, one of two signers removed, an unsigned paper's text edited) must be accepted by every oracle: they show that the oracles are not
merely strict. It writes its report to target/mutation-report.txt.

EXTENSION POINT (a later wave): the third oracle is the cross-check of a document against the database it was made from, tools/db_check.py. It needs a SQLite
file and a paper id, which the controls do not have, so it is not run here. A mutation of the record, rather than of the document (a changed contention text
in an unsigned paper, which no structural oracle can see), is listed under DEFERRED and is reported as such; when the database oracle is wired in, add it to
ORACLES in structure_check.py, give it a run(...) like the others, and move the deferred mutations into MUTATIONS with rejects={"db"}.
"""
import argparse
import copy
import os
import random
import sys
from collections import namedtuple

from lxml import etree

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)  # python3 -I does not put the script's directory on the path
sys.dont_write_bytecode = True  # the tools directory holds sources only
import structure_check as sc  # noqa: E402

XH = sc.XH
NS = {"h": XH}
RNG = frozenset({"rng-lxml", "rng-xmllint"})
SCH = frozenset({"schematron"})
PY = frozenset({"structure"})
ALL = RNG | SCH | PY

WHY = {
    "generic": "the grammar says a sentence is clauses and a clause is spans; it does not read what the spans say or which of them a sentence has",
    "whitespace": "RELAX NG ignores white space between elements, so it cannot see white space that was added",
    "unique": "RELAX NG cannot say that identifiers are unique",
    "sha": "neither RELAX NG nor XPath 1.0 can compute a SHA-256 digest; only structure_check.py recomputes it",
    "owner": "RELAX NG knows the form of an origin, owner/path; it does not know that the owner is the paper or the paragraph the span stands in",
    "heading": "the grammar allows a heading to be missing, as the format says a heading is optional; the captions of the rule are checked by the other oracles",
    "numeral": "the grammar says that a numeral is text; the forms of numerals and the order of item numbers are checked by the other oracles",
    "sch-order": "the Schematron holds the order of the sentences only where the rule gives it (a contention first); the grammar and structure_check.py hold all of it",
    "markdown": "the mutation changes the Markdown rendition, which only structure_check.py reads",
    "sch-partial": "the Schematron does not assert this; the grammar and structure_check.py do",
}

Mutation = namedtuple("Mutation", "name state apply rejects blind codes codes_sch markdown")
MUTATIONS = []
VALID = []


def mutation(name, rejects, state="any", blind=(), codes=(), codes_sch=None, markdown=False):
    """Registers a mutation. blind is a list of (oracle set, reason key); codes are the violation codes that structure_check must report (and, unless
    codes_sch says otherwise, the Schematron roles)."""
    def register(fn):
        MUTATIONS.append(Mutation(name, state, fn, frozenset(rejects), tuple(blind), frozenset(codes), frozenset(codes if codes_sch is None else codes_sch), markdown))
        return fn
    return register


def valid(name, state="any"):
    """Registers a change that is not a defect: every oracle must accept the changed document."""
    def register(fn):
        VALID.append(Mutation(name, state, fn, frozenset(), (), frozenset(), frozenset(), False))
        return fn
    return register


# ---------------------------------------------------------------------------------------------------------------------------- a control being changed

class Case:
    """A copy of one control document, which a mutation changes in place."""

    def __init__(self, control, rng):
        self.control = control
        self.root = etree.fromstring(control.data, etree.XMLParser(resolve_entities=False, no_network=True))
        self.md = control.md
        self.rng = rng

    def all(self, expr):
        return self.root.xpath(expr, namespaces=NS)

    def pick(self, expr):
        found = self.all(expr)
        return self.rng.choice(found) if found else None

    def sec(self, ident):
        found = self.all("//h:section[@data-id='%s']" % ident)
        return found[0] if found else None

    def document_id(self):
        return self.all("//h:article")[0].get("data-id")

    def data(self):
        return etree.tostring(self.root, xml_declaration=True, encoding="UTF-8")


def q(name):
    return "{%s}%s" % (XH, name)


def remove(el):
    """Removes an element and leaves the white space that followed it where it was."""
    parent, previous, tail = el.getparent(), el.getprevious(), el.tail
    if tail:
        if previous is not None:
            previous.tail = (previous.tail or "") + tail
        else:
            parent.text = (parent.text or "") + tail
    parent.remove(el)


def swap(a, b):
    """Exchanges two siblings; the white space after each stays at its place."""
    parent = a.getparent()
    assert parent is b.getparent()
    first, second = (a, b) if parent.index(a) < parent.index(b) else (b, a)
    i, j = parent.index(first), parent.index(second)
    t_first, t_second = first.tail, second.tail
    parent.remove(first)
    parent.remove(second)
    parent.insert(i, second)
    parent.insert(j, first)
    second.tail, first.tail = t_first, t_second


def make(tag, attributes, *children, text=None):
    el = etree.Element(q(tag), nsmap={None: XH})
    for k, v in attributes.items():
        el.set(k, v)
    el.text = text
    for c in children:
        el.append(c)
    return el


def span(cls, text, **attributes):
    return make("span", dict({"class": cls}, **{k.replace("_", "-"): v for k, v in attributes.items()}), text=text)


def clause(*spans):
    return make("span", {"data-level": "clause"}, *spans)


def sentence(kind, *clauses):
    return make("p", {"data-type": kind}, *clauses)


def paragraph(kind, ident, *sentences):
    return make("section", {"data-level": "paragraph", "data-type": kind, "data-id": ident}, *sentences)


def contact_label():
    return clause(span("rule", "Address, e-mail address, and telephone number", data_words="ADDRESS_EMAIL_AND_TELEPHONE", data_provision="a.s2"), span("punctuation", ":"))


def signer_paragraph(document_id, index):
    who = "%s/signer[%d]" % (document_id, index)
    return paragraph("SignerParagraph", "a_signer_%d" % (index + 40),
                     sentence("SignerSentence", clause(span("datum", "X. Added (a placeholder)", data_origin=who + "/name"), span("punctuation", ", "),
                                                       span("rule", "attorney of record", data_words="ATTORNEY_OF_RECORD", data_provision="a.s1.signed"), span("punctuation", "."))),
                     sentence("ContactSentence", contact_label(),
                              clause(span("punctuation", " "), span("datum", "9 Added Way", data_origin=who + "/contact/address"), span("punctuation", "; "),
                                     span("datum", "added@example.invalid", data_origin=who + "/contact/email"), span("punctuation", "; "),
                                     span("datum", "+0 000 000 0009", data_origin=who + "/contact/telephone"), span("punctuation", "."))))


def signed_paragraph(document_id):
    return paragraph("SignedParagraph", "a_signed_extra",
                     sentence("SignedSentence", clause(span("rule", "Signed", data_words="SIGNED", data_provision="a.s1.signed"), span("punctuation", ":")),
                              clause(span("punctuation", " "), span("datum", "3 January 2000", data_origin=document_id + "/signature/date"), span("punctuation", " ("),
                                     span("datum", "sha256:" + "0" * 64, data_origin=document_id + "/signature/digest"), span("punctuation", ")."))))


def unsigned_paragraph():
    return paragraph("UnsignedParagraph", "a_unsigned_extra",
                     sentence("UnsignedSentence", clause(span("rule", "Unsigned", data_words="UNSIGNED", data_provision="a.s4.unsigned"), span("punctuation", "."))),
                     sentence("EmptyContactSentence", contact_label(), clause(span("punctuation", " —"))))


def one_warrant(c):
    """The paragraphs of (b)(2) that have exactly one warrant sentence: taking it away leaves a legal contention that is warranted by nothing."""
    return [p for p in c.all("//h:section[@data-type='LegalContentionParagraph']")
            if len(p.xpath("h:p[@data-type='ExistingLawSentence' or @data-type='ArgumentSentence']", namespaces=NS)) == 1]


# ---------------------------------------------------------------------------------------------------------------------------- the mutations: the order of the document

@mutation("delete-part-a", ALL, codes={"order"})
def _delete_part_a(c):
    a = c.sec("a")
    if a is None:
        return False
    remove(a)
    return True


@mutation("delete-b4", ALL, codes={"order"})
def _delete_b4(c):
    b4 = c.sec("b_4")
    if b4 is None:
        return False
    remove(b4)
    return True


@mutation("delete-a-paragraph-of-b", ALL, codes={"order"})
def _delete_b_paragraph(c):
    victim = c.pick("//h:section[@data-id='b']/h:section")
    if victim is None:
        return False
    remove(victim)
    return True


@mutation("swap-b2-b3", ALL, codes={"order"})
def _swap_b2_b3(c):
    swap(c.sec("b_2"), c.sec("b_3"))
    return True


@mutation("reorder-the-paragraphs-of-b", ALL, codes={"order"})
def _reorder_b(c):
    b = c.sec("b")
    items = list(b.xpath("h:section", namespaces=NS))
    for _ in range(20):
        shuffled = items[:]
        c.rng.shuffle(shuffled)
        if shuffled != items:
            break
    texts = [s.tail for s in items]
    for s in items:
        b.remove(s)
    at = 1 if b.xpath("h:h2", namespaces=NS) else 0
    for k, s in enumerate(shuffled):
        s.tail = texts[k]
        b.insert(at + k, s)
    return True


@mutation("swap-identity-and-a", ALL, codes={"order"})
def _swap_identity_a(c):
    swap(c.sec("identity"), c.sec("a"))
    return True


@mutation("swap-a-and-b", ALL, codes={"order"})
def _swap_a_b(c):
    swap(c.sec("a"), c.sec("b"))
    return True


@mutation("swap-the-subsections-of-b3", ALL, codes={"order"})
def _swap_b3_subsections(c):
    s, i = c.all("//h:section[@data-type='SupportedSubsection']"), c.all("//h:section[@data-type='IdentifiedSubsection']")
    if not (s and i):
        return False
    swap(s[0], i[0])
    return True


@mutation("swap-the-subsections-of-b4", ALL, codes={"order"})
def _swap_b4_subsections(c):
    w, b = c.all("//h:section[@data-type='WarrantedDenialsSubsection']"), c.all("//h:section[@data-type='BeliefDenialsSubsection']")
    if not (w and b):
        return False
    swap(w[0], b[0])
    return True


# ---------------------------------------------------------------------------------------------------------------------------- the state of the paper

@mutation("change-data-state-to-signed", ALL, state="unsigned", codes={"state"})
def _state_signed(c):
    c.all("//h:article")[0].set("data-state", "signed")
    return True


@mutation("change-data-state-to-unsigned", ALL, state="signed", codes={"state"})
def _state_unsigned(c):
    c.all("//h:article")[0].set("data-state", "unsigned")
    return True


@mutation("add-a-signer-to-an-unsigned-paper", ALL, state="unsigned", codes={"unsigned"})
def _add_signer(c):
    a = c.sec("a")
    a.insert(list(a).index(a.xpath("h:section", namespaces=NS)[0]) + 1, signer_paragraph(c.document_id(), 1))
    return True


@mutation("add-a-signed-sentence-to-an-unsigned-paper", ALL, state="unsigned", codes={"unsigned"})
def _add_signed(c):
    a = c.sec("a")
    a.insert(list(a).index(a.xpath("h:section", namespaces=NS)[0]) + 1, signed_paragraph(c.document_id()))
    return True


@mutation("add-the-unsigned-sentence-to-a-signed-paper", ALL, state="signed", codes={"signed"})
def _add_unsigned(c):
    a = c.sec("a")
    a.insert(list(a).index(a.xpath("h:section", namespaces=NS)[0]), unsigned_paragraph())
    return True


@mutation("delete-the-unsigned-sentence", ALL, state="unsigned", codes={"unsigned"})
def _delete_unsigned(c):
    p = c.pick("//h:p[@data-type='UnsignedSentence']")
    if p is None:
        return False
    remove(p)
    return True


@mutation("turn-unsigned-into-signed-words", ALL, state="unsigned", codes={"unsigned", "rule-span"})  # "signed" is in "an unsigned paper", but not at a word boundary
def _unsigned_words(c):
    s = c.pick("//h:span[@class='rule'][@data-words='UNSIGNED']")
    if s is None:
        return False
    s.text = "Signed"
    following = s.getnext()
    if following is not None:
        following.text = ":"
    return True


@mutation("delete-every-signer-paragraph", ALL, state="signed", codes={"signed"})
def _delete_signers(c):
    signers = c.all("//h:section[@data-type='SignerParagraph']")
    if not signers:
        return False
    for s in signers:
        remove(s)
    return True


@mutation("delete-the-signed-paragraph", ALL, state="signed", codes={"signed"})
def _delete_signed_paragraph(c):
    p = c.pick("//h:section[@data-type='SignedParagraph']")
    if p is None:
        return False
    remove(p)
    return True


@mutation("delete-the-capacity-of-a-signer", SCH | PY, state="signed", blind=[(RNG, "generic")], codes={"signed"})
def _delete_capacity(c):
    s = c.pick("//h:span[@class='rule'][@data-words='ATTORNEY_OF_RECORD' or @data-words='UNREPRESENTED_PARTY']")
    if s is None:
        return False
    previous = s.getprevious()
    remove(s)
    if previous is not None and previous.get("class") == "punctuation":
        remove(previous)
    return True


@mutation("delete-the-email-address-of-a-signer", SCH | PY, state="signed", blind=[(RNG, "generic")], codes={"signed"})
def _delete_email(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/contact/email')]")
    if s is None:
        return False
    previous = s.getprevious()
    remove(s)
    if previous is not None and previous.get("class") == "punctuation":
        remove(previous)
    return True


@mutation("delete-the-date-of-the-signature", SCH | PY, state="signed", blind=[(RNG, "generic")], codes={"signed"})
def _delete_signature_date(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/signature/date')]")
    if s is None:
        return False
    remove(s)
    return True


@mutation("delete-the-affidavit-sentence", ALL, codes={"affidavit"})
def _delete_affidavit(c):
    p = c.pick("//h:section[@data-type='VerificationParagraph']/h:p")
    if p is None:
        return False
    remove(p)
    return True


# ---------------------------------------------------------------------------------------------------------------------------- Rule 11(b)(1) and (b)(2)

@mutation("delete-the-purpose-sentence", ALL, codes={"purpose"})
def _delete_purpose(c):
    p = c.pick("//h:section[@data-id='b_1']//h:p")
    if p is None:
        return False
    remove(p)
    return True


@mutation("drop-a-warrant-sentence", ALL, codes={"warrant"})
def _drop_warrant(c):
    paragraphs = one_warrant(c)
    if not paragraphs:
        return False
    for p in c.rng.choice(paragraphs).xpath("h:p[@data-type='ExistingLawSentence' or @data-type='ArgumentSentence' or @data-type='AnchorsSentence']", namespaces=NS):
        remove(p)
    return True


@mutation("delete-the-label-of-a-warrant", SCH | PY, blind=[(RNG, "generic")], codes={"warrant"})
def _delete_warrant_label(c):
    paragraphs = one_warrant(c)
    if not paragraphs:
        return False
    p = c.rng.choice(paragraphs).xpath("h:p[@data-type='ExistingLawSentence' or @data-type='ArgumentSentence']", namespaces=NS)[0]
    remove(p[0])
    return True


@mutation("existing-law-warrant-names-no-authority", SCH | PY, blind=[(RNG, "generic")], codes={"authority"})
def _no_authority(c):
    p = c.pick("//h:p[@data-type='ExistingLawSentence']")
    if p is None:
        return False
    for s in p.xpath(".//h:span[@class='datum']", namespaces=NS):
        remove(s)
    return True


@mutation("anchors-sentence-names-no-authority", SCH | PY, blind=[(RNG, "generic")], codes={"authority"})
def _no_anchor(c):
    p = c.pick("//h:p[@data-type='AnchorsSentence']")
    if p is None:
        return False
    for s in p.xpath(".//h:span[@class='datum']", namespaces=NS):
        remove(s)
    return True


@mutation("reorder-the-sentences-of-a-legal-contention", ALL, codes={"order"}, codes_sch={"warrant"})
def _reorder_legal(c):
    p = c.pick("//h:section[@data-type='LegalContentionParagraph']")
    if p is None:
        return False
    swap(*p.xpath("h:p", namespaces=NS)[:2])
    return True


# ---------------------------------------------------------------------------------------------------------------------------- Rule 11(b)(3)

@mutation("drop-the-support-sentence", ALL, codes={"support"})
def _drop_support(c):
    p = c.pick("//h:p[@data-type='SupportSentence']")
    if p is None:
        return False
    remove(p)
    return True


@mutation("support-sentence-names-no-item", SCH | PY, blind=[(RNG, "generic")], codes={"support"})
def _support_no_item(c):
    p = c.pick("//h:p[@data-type='SupportSentence']")
    if p is None:
        return False
    for s in p.xpath(".//h:span[@class='datum']", namespaces=NS):
        remove(s)
    return True


@mutation("move-a-supported-paragraph-to-the-identified-subsection", ALL, codes={"identified"})
def _move_supported(c):
    p, target = c.pick("//h:section[@data-type='SupportedParagraph']"), c.pick("//h:section[@data-type='IdentifiedSubsection']")
    if p is None or target is None:
        return False
    remove(p)
    target.append(p)
    return True


@mutation("move-an-identified-paragraph-to-the-supported-subsection", ALL, codes={"support"})
def _move_identified(c):
    p, target = c.pick("//h:section[@data-type='IdentifiedParagraph']"), c.pick("//h:section[@data-type='SupportedSubsection']")
    if p is None or target is None:
        return False
    remove(p)
    target.append(p)
    return True


@mutation("add-a-support-sentence-to-an-identified-paragraph", ALL, codes={"identified"})
def _support_in_identified(c):
    source, p = c.pick("//h:p[@data-type='SupportSentence']"), c.pick("//h:section[@data-type='IdentifiedParagraph']")
    if source is None or p is None:
        return False
    p.insert(list(p).index(p.xpath("h:p", namespaces=NS)[0]) + 1, copy.deepcopy(source))
    return True


# ---------------------------------------------------------------------------------------------------------------------------- Rule 11(b)(4)

@mutation("move-a-denial-to-the-other-subsection", ALL, codes={"denial"})
def _move_denial(c):
    p, target = c.pick("//h:section[@data-type='WarrantedDenialParagraph']"), c.pick("//h:section[@data-type='BeliefDenialsSubsection']")
    if p is None or target is None:
        return False
    remove(p)
    target.append(p)
    return True


@mutation("drop-the-warranted-on-the-evidence-sentence", ALL, codes={"denial"})
def _drop_warranted(c):
    p = c.pick("//h:p[@data-type='WarrantedOnEvidenceSentence']")
    if p is None:
        return False
    remove(p)
    return True


@mutation("drop-the-belief-sentence", ALL, codes={"denial"})
def _drop_belief(c):
    p = c.pick("//h:p[@data-type='BeliefSentence']")
    if p is None:
        return False
    remove(p)
    return True


@mutation("denial-warranted-on-the-evidence-names-no-item", SCH | PY, blind=[(RNG, "generic")], codes={"denial"})
def _denial_no_item(c):
    p = c.pick("//h:p[@data-type='WarrantedOnEvidenceSentence']")
    if p is None:
        return False
    for s in p.xpath(".//h:span[@class='datum']", namespaces=NS):
        remove(s)
    return True


# ---------------------------------------------------------------------------------------------------------------------------- sentences and paragraphs

@mutation("reorder-the-sentences-of-a-paragraph", RNG | PY, blind=[(SCH, "sch-order")], codes={"order"})
def _reorder_sentences(c):
    p = c.pick("//h:section[@data-level='paragraph'][count(h:p) >= 2]")
    if p is None:
        return False
    swap(*p.xpath("h:p", namespaces=NS)[:2])
    return True


@mutation("change-the-type-of-a-sentence", RNG | PY, blind=[(SCH, "sch-order")], codes={"order"})
def _retype_sentence(c):
    p = c.pick("//h:p[@data-type='SupportSentence']")
    if p is None:
        return False
    p.set("data-type", "WarrantedOnEvidenceSentence")
    return True


@mutation("put-a-sentence-outside-a-paragraph", ALL, codes={"sentence-place"})
def _sentence_outside(c):
    p = c.pick("//h:section[@data-level='paragraph']/h:p")
    if p is None:
        return False
    paragraph_section = p.getparent()
    remove(p)
    paragraph_section.getparent().insert(list(paragraph_section.getparent()).index(paragraph_section), p)
    return True


@mutation("put-a-paragraph-inside-a-paragraph", ALL, codes={"sentence-place"})
def _paragraph_in_paragraph(c):
    p = c.pick("//h:section[@data-level='paragraph'][following-sibling::h:section[@data-level='paragraph']]")
    if p is None:
        return False
    nxt = p.getnext()
    remove(nxt)
    p.append(nxt)
    return True


@mutation("change-the-type-of-a-subsection", ALL, codes={"order"}, codes_sch={"heading"})
def _retype_subsection(c):
    s = c.pick("//h:section[@data-type='SupportedSubsection']")
    if s is None:
        return False
    s.set("data-type", "IdentifiedSubsection")
    return True


@mutation("change-a-data-level", RNG | SCH | PY)
def _change_level(c):
    s = c.pick("//h:section[@data-level='paragraph']")
    if s is None:
        return False
    s.set("data-level", "section")
    return True


# ---------------------------------------------------------------------------------------------------------------------------- the rule's words, spans, text and white space

@mutation("replace-a-rule-word-by-a-non-rule-word", ALL, codes={"rule-span"})
def _nonrule_word(c):
    s = c.pick("//h:span[@class='rule']")
    s.text = "banana"
    return True


@mutation("misquote-the-rule-with-a-hyphen-for-a-space", ALL, codes={"rule-span"})
def _hyphen_for_space(c):
    s = c.pick("//h:span[@class='rule'][contains(., ' ')]")
    if s is None:
        return False
    s.text = s.text.replace(" ", "-", 1)
    return True


@mutation("change-a-data-provision-to-another-provision", ALL, codes={"rule-span"})
def _other_provision(c):
    s = c.pick("//h:span[@class='rule'][@data-provision!='c.6.s1']")
    s.set("data-provision", "c.6.s1")
    return True


@mutation("change-a-data-provision-to-one-that-is-not-in-the-outline", ALL, codes={"rule-span"})
def _unknown_provision(c):
    s = c.pick("//h:span[@class='rule']")
    s.set("data-provision", "x.y")
    return True


@mutation("delete-data-words", ALL, codes={"rule-span"})
def _delete_words(c):
    s = c.pick("//h:span[@class='rule']")
    del s.attrib["data-words"]
    return True


@mutation("pad-a-rule-span-with-white-space", ALL, codes={"whitespace"})
def _pad_rule(c):
    s = c.pick("//h:span[@class='rule']")
    s.text = s.text + " "
    return True


@mutation("double-a-space-in-punctuation", ALL, codes={"whitespace"})
def _double_space(c):
    s = c.pick("//h:span[@class='punctuation'][contains(., ' ')]")
    s.text = s.text.replace(" ", "  ", 1)
    return True


@mutation("insert-text-outside-a-span", ALL, codes={"text-outside"})
def _text_in_p(c):
    p = c.pick("//h:p")
    p.text = "stray"
    return True


@mutation("insert-text-in-a-section", ALL, codes={"text-outside"})
def _text_in_section(c):
    s = c.pick("//h:section")
    s.text = (s.text or "") + "stray"
    return True


@mutation("insert-text-in-a-heading", ALL, codes={"text-outside"})
def _text_in_heading(c):
    h = c.pick("//h:h1 | //h:h2 | //h:h3 | //h:h4 | //h:h5")
    h.text = "stray"
    return True


@mutation("add-white-space-inside-a-sentence", SCH | PY, blind=[(RNG, "whitespace")], codes={"whitespace"})
def _ws_in_p(c):
    p = c.pick("//h:p[count(h:span) >= 2]")
    if p is None:
        return False
    p[0].tail = "\n  "
    return True


@mutation("add-white-space-inside-a-heading", SCH | PY, blind=[(RNG, "whitespace")], codes={"whitespace"})
def _ws_in_heading(c):
    h = c.pick("//h:h2[count(h:span) >= 2] | //h:h3[count(h:span) >= 2] | //h:h4[count(h:span) >= 2] | //h:h5[count(h:span) >= 2]")
    if h is None:
        return False
    h[0].tail = " "
    return True


@mutation("add-white-space-inside-a-clause", SCH | PY, blind=[(RNG, "whitespace")], codes={"whitespace"})
def _ws_in_clause(c):
    cl = c.pick("//h:span[@data-level='clause'][count(h:span) >= 2]")
    if cl is None:
        return False
    cl[0].tail = " "
    return True


# ---------------------------------------------------------------------------------------------------------------------------- origins

@mutation("delete-a-data-origin", ALL, codes={"origin"})
def _delete_origin(c):
    s = c.pick("//h:span[@class='content' or @class='datum']")
    del s.attrib["data-origin"]
    return True


@mutation("use-another-paragraphs-id-as-the-owner-of-an-origin", SCH | PY, blind=[(RNG, "owner")], codes={"origin"})
def _other_owner(c):
    spans = c.all("//h:section[@data-level='paragraph'][@data-type='LegalContentionParagraph' or @data-type='SupportedParagraph' or @data-type='IdentifiedParagraph' or "
                  "@data-type='WarrantedDenialParagraph' or @data-type='BeliefDenialParagraph']//h:span[@class='content' or @class='datum']")
    ids = sorted({p.get("data-id") for p in c.all("//h:section[@data-level='paragraph']")})
    if not spans or len(ids) < 2:
        return False
    s = c.rng.choice(spans)
    own = s.get("data-origin").partition("/")[0]
    other = c.rng.choice([i for i in ids if i != own])
    s.set("data-origin", other + "/" + s.get("data-origin").partition("/")[2])
    return True


@mutation("use-another-id-as-the-owner-of-a-paper-origin", SCH | PY, blind=[(RNG, "owner")], codes={"origin"})
def _other_paper_owner(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/court') or contains(@data-origin, '/date')]")
    if s is None:
        return False
    s.set("data-origin", "OTHER" + "/" + s.get("data-origin").partition("/")[2])
    return True


@mutation("give-an-origin-a-path-that-is-not-a-form-of-the-format", SCH | PY, blind=[(RNG, "owner")], codes={"origin"})
def _unknown_path(c):
    s = c.pick("//h:span[@class='content' or @class='datum']")
    s.set("data-origin", s.get("data-origin").partition("/")[0] + "/nonsense")
    return True


# ---------------------------------------------------------------------------------------------------------------------------- numerals, item numbers, headings, identifiers

@mutation("break-the-form-of-an-item-numeral", SCH | PY, blind=[(RNG, "numeral")], codes={"numeral"})
def _break_numeral(c):
    s = c.pick("//h:h4/h:span[1][@class='numeral'][contains(., '.')] | //h:h5/h:span[1][@class='numeral'][contains(., '.')]")
    if s is None:
        return False
    s.text = s.text.replace(".", "")
    return True


@mutation("duplicate-an-item-number", SCH | PY, blind=[(RNG, "numeral")], codes={"item-numbers"})
def _duplicate_item(c):
    p = c.pick("//h:section[@data-level='paragraph'][preceding-sibling::h:section[@data-level='paragraph']][h:h4/h:span[1][@class='numeral'] or h:h5/h:span[1][@class='numeral']]")
    if p is None:
        return False
    previous = p.xpath("preceding-sibling::h:section[@data-level='paragraph'][h:h4/h:span[1][@class='numeral'] or h:h5/h:span[1][@class='numeral']][1]", namespaces=NS)
    if not previous:
        return False
    mine = p.xpath("(h:h4|h:h5)/h:span[1]", namespaces=NS)[0]
    mine.text = previous[0].xpath("(h:h4|h:h5)/h:span[1]", namespaces=NS)[0].text
    return True


@mutation("make-item-numbers-descend", SCH | PY, blind=[(RNG, "numeral")], codes={"item-numbers"})
def _descend_items(c):
    p = c.pick("//h:section[@data-level='paragraph'][preceding-sibling::h:section[@data-level='paragraph'][h:h4/h:span[1][@class='numeral'] or h:h5/h:span[1][@class='numeral']]]"
               "[h:h4/h:span[1][@class='numeral'] or h:h5/h:span[1][@class='numeral']]")
    if p is None:
        return False
    previous = p.xpath("preceding-sibling::h:section[@data-level='paragraph'][h:h4/h:span[1][@class='numeral'] or h:h5/h:span[1][@class='numeral']][1]", namespaces=NS)[0]
    a, b = p.xpath("(h:h4|h:h5)/h:span[1]", namespaces=NS)[0], previous.xpath("(h:h4|h:h5)/h:span[1]", namespaces=NS)[0]
    a.text, b.text = b.text, a.text
    return True


@mutation("change-the-level-of-a-heading", ALL, codes={"heading"})
def _heading_level(c):
    h = c.pick("//h:h1 | //h:h2 | //h:h3 | //h:h4 | //h:h5")
    level = int(etree.QName(h).localname[1])
    h.tag = q("h%d" % (level % 5 + 1))
    return True


@mutation("delete-the-heading-of-a-part-or-section", SCH | PY, blind=[(RNG, "heading")], codes={"heading"})
def _delete_heading(c):
    h = c.pick("//h:section[@data-level='part' or @data-level='section' or @data-level='subsection']/*[self::h:h1 or self::h:h2 or self::h:h3 or self::h:h4]")
    remove(h)
    return True


@mutation("give-a-subdivision-the-wrong-label", SCH | PY, blind=[(RNG, "numeral")], codes={"heading"})
def _wrong_label(c):
    s = c.pick("//h:section[@data-id='b_1' or @data-id='b_2' or @data-id='b_3' or @data-id='b_4']/h:h3/h:span[1]")
    s.text = "(b)(5)"
    return True


@mutation("use-an-id-twice", SCH | PY, blind=[(RNG, "unique")], codes={"ids"})
def _duplicate_id(c):
    paragraphs = c.all("//h:section[@data-level='paragraph']")
    a, b = c.rng.sample(paragraphs, 2)
    b.set("data-id", a.get("data-id"))
    return True


@mutation("add-an-attribute-that-the-format-does-not-have", ALL, codes={"elements"})
def _extra_attribute(c):
    c.pick("//h:p").set("data-foo", "x")
    return True


@mutation("give-a-span-a-class-that-the-format-does-not-have", ALL, codes={"elements"})
def _unknown_class(c):
    c.pick("//h:span[@class='content']").set("class", "shout")
    return True


@mutation("make-the-title-in-the-head-differ-from-the-title-of-the-paper", SCH | PY, blind=[(RNG, "generic")], codes={"envelope"})
def _title_differs(c):
    t = c.all("//h:head/h:title")[0]
    t.text = t.text + " (edited)"
    return True


# ---------------------------------------------------------------------------------------------------------------------------- what a signature binds

@mutation("alter-one-character-of-a-contention-text", PY, state="signed", blind=[(RNG | SCH, "sha")], codes={"digest"})
def _alter_contention(c):
    s = c.pick("//h:section[@data-id='b']//h:span[@class='content'][contains(@data-origin, '/text')]")
    if s is None:
        return False
    s.text = ("X" if s.text[0] != "X" else "Y") + s.text[1:]
    return True


@mutation("alter-one-character-of-the-title", PY, state="signed", blind=[(RNG | SCH, "sha")], codes={"digest"})
def _alter_title(c):
    s = c.pick("//h:h1/h:span")
    s.text = s.text + "!"
    c.all("//h:head/h:title")[0].text = s.text  # the title in the head stays the title of the paper, so that only the binding is broken
    return True


@mutation("alter-the-digest", PY, state="signed", blind=[(RNG | SCH, "sha")], codes={"digest"})
def _alter_digest(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/signature/digest')]")
    last = s.text[-1]
    s.text = s.text[:-1] + ("0" if last != "0" else "1")
    return True


@mutation("write-the-digest-without-its-prefix", SCH | PY, state="signed", blind=[(RNG, "generic")], codes={"digest"})
def _digest_prefix(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/signature/digest')]")
    s.text = s.text.replace("sha256:", "")
    return True


@mutation("swap-two-legal-contentions-of-a-signed-paper", SCH | PY, state="signed", blind=[(RNG, "numeral")], codes={"item-numbers", "digest"}, codes_sch={"item-numbers"})
def _swap_legal(c):
    ps = c.all("//h:section[@data-id='b_2']/h:section")
    if len(ps) < 2:
        return False
    swap(ps[0], ps[1])
    return True


# ---------------------------------------------------------------------------------------------------------------------------- the Markdown rendition

@mutation("markdown-loses-a-sentence", PY, blind=[(RNG | SCH, "markdown")], codes={"markdown"}, markdown=True)
def _md_drop(c):
    lines = c.md.split("\n")
    candidates = [i for i, line in enumerate(lines) if line.strip() and not line.startswith("#")]
    if not candidates:
        return False
    del lines[c.rng.choice(candidates)]
    c.md = "\n".join(lines)
    return True


@mutation("markdown-changes-a-heading-level", PY, blind=[(RNG | SCH, "markdown")], codes={"markdown"}, markdown=True)
def _md_level(c):
    lines = c.md.split("\n")
    candidates = [i for i, line in enumerate(lines) if line.startswith("## ")]
    if not candidates:
        return False
    i = c.rng.choice(candidates)
    lines[i] = "#" + lines[i]
    c.md = "\n".join(lines)
    return True


@mutation("markdown-says-something-more", PY, blind=[(RNG | SCH, "markdown")], codes={"markdown"}, markdown=True)
def _md_more(c):
    c.md = c.md + "\nThis paper is excellent.\n"
    return True


# ---------------------------------------------------------------------------------------------------------------------------- changes that are not defects

@valid("move-the-white-space-between-blocks")
def _reindent(c):
    for el in c.all("//h:article | //h:section"):
        if el.text and not el.text.strip():
            el.text = "\n\t\t"
        for child in el:
            if child.tail and not child.tail.strip() and child.tag in (q("section"), q("h1"), q("h2"), q("h3"), q("h4"), q("h5"), q("p")):
                child.tail = "\n\t\t"
    return True


@valid("reverse-the-order-of-the-attributes")
def _attribute_order(c):
    for el in c.root.iter():
        if isinstance(el.tag, str) and len(el.attrib) > 1:
            items = list(el.attrib.items())
            el.attrib.clear()
            for k, v in reversed(items):
                el.set(k, v)
    return True


@valid("delete-one-of-two-signers", state="signed")
def _one_of_two(c):
    signers = c.all("//h:section[@data-type='SignerParagraph']")
    if len(signers) < 2:
        return False
    remove(signers[-1])
    return True


@valid("edit-a-contention-of-an-unsigned-paper", state="unsigned")
def _edit_unsigned(c):
    s = c.pick("//h:span[@class='content'][contains(@data-origin, '/text')]")
    if s is None:
        return False
    s.text = s.text + " (edited)"
    return True


@valid("rename-the-paper-consistently")
def _rename(c):
    old = c.document_id()
    for s in c.all("//h:span[@data-origin]"):
        if s.get("data-origin").startswith(old + "/"):
            s.set("data-origin", "RENAMED-9/" + s.get("data-origin").partition("/")[2])
    c.all("//h:article")[0].set("data-id", "RENAMED-9")
    return True


@valid("add-a-link-to-a-datum")
def _link(c):
    s = c.pick("//h:span[@class='datum'][not(@data-link)]")
    if s is None:
        return False
    s.set("data-link", "https://example.invalid/added")
    return True


DEFERRED = [
    ("alter-the-text-of-a-contention-in-an-unsigned-paper", "valid as a document, so no structural oracle can see it; the database oracle compares the text with the record"),
    ("alter-the-citation-of-an-authority", "likewise: only the record says what the citation of the authority is"),
    ("drop-a-factual-contention-that-the-record-has", "a document with fewer contentions is a valid document; the database oracle knows the paper has one more"),
]


# ---------------------------------------------------------------------------------------------------------------------------- running

Control = namedtuple("Control", "name data md state")


def load_controls(directory):
    controls = []
    for name in sorted(os.listdir(directory)):
        if not name.endswith(".xhtml"):
            continue
        with open(os.path.join(directory, name), "rb") as f:
            data = f.read()
        md_path = os.path.join(directory, name[:-6] + ".md")
        md = open(md_path, encoding="utf-8").read() if os.path.isfile(md_path) else None
        state = etree.fromstring(data).xpath("//h:article/@data-state", namespaces=NS)[0]
        controls.append(Control(name[:-6], data, md, state))
    return controls


def reason(key):
    return WHY[key]


def choose(m, controls, args):
    """The controls that the mutation is applied to: those it applies to, in an order that the seed fixes, as many as the arguments say."""
    pool = [c for c in controls if m.state in ("any", c.state)]
    random.Random("%s|%s|pool" % (args.seed, m.name)).shuffle(pool)
    usable = [c for c in pool if m.apply(Case(c, random.Random("%s|%s|%s" % (args.seed, m.name, c.name))))]
    return usable if args.all_controls else usable[:args.per_mutation]


def write_mutants(args):
    """Writes every mutated document (and every valid change) as DIR/<mutation>__<control>.xhtml, and runs no oracle: for the tests that run other tools on them."""
    controls = load_controls(args.controls)
    if not controls:
        print("no control documents in %s: run the JUnit test FixtureDocumentsTest first" % args.controls, file=sys.stderr)
        return 2
    os.makedirs(args.write_mutants, exist_ok=True)
    written = 0
    for m in MUTATIONS + VALID:
        if args.only and m.name != args.only:
            continue
        for control in choose(m, controls, args):
            case = Case(control, random.Random("%s|%s|%s" % (args.seed, m.name, control.name)))
            m.apply(case)
            with open(os.path.join(args.write_mutants, "%s__%s.xhtml" % (m.name, control.name)), "wb") as f:
                f.write(case.data())
            written += 1
    print("%d mutated documents written to %s" % (written, args.write_mutants))
    return 0


def run(args):
    oracles = sc.Oracles()
    available = set(oracles.want)
    for name, why in oracles.unavailable.items():
        print("the oracle %s is not available: %s" % (name, why))
    if args.require_all_oracles and oracles.unavailable:
        return 2, ["an oracle is not available"], []
    controls = load_controls(args.controls)
    if not controls:
        print("no control documents in %s: run the JUnit test FixtureDocumentsTest first" % args.controls, file=sys.stderr)
        return 2, ["no controls"], []
    failures, lines = [], []

    lines.append("Rule 11 documents: the oracles against %d seeded mutations" % len(MUTATIONS))
    lines.append("seed %s; controls in %s; oracles run: %s" % (args.seed, os.path.relpath(args.controls, ROOT), " ".join(o for o in sc.ORACLES if o in available)))
    if oracles.unavailable:
        lines.append("oracles NOT run: " + "; ".join("%s (%s)" % kv for kv in oracles.unavailable.items()))
    lines.append("third oracle (database cross-check, tools/db_check.py): extension point, not run in this wave; %d mutations are deferred to it" % len(DEFERRED))
    lines.append("")
    lines.append("CONTROLS (every oracle must accept each)")
    for control in controls:
        verdicts = oracles.run(control.data, control.md)
        bad = [o for o, v in verdicts.items() if v.rejected]
        lines.append("  %-22s %-9s %s" % (control.name, control.state, "accepted by all" if not bad else "REJECTED by " + ", ".join(bad)))
        if bad:
            failures.append("the control %s is rejected by %s: %s" % (control.name, ", ".join(bad), verdicts[bad[0]].messages[:2]))
    lines.append("")

    columns = [o for o in sc.ORACLES if o in available]
    header = "  %-62s %-20s " % ("mutation", "control") + " ".join("%-11s" % o for o in columns)
    lines.append("MUTATIONS (REJ = rejected, acc = accepted; * the oracle was declared to reject it; ~ declared unable to see it; + declared unable, but rejected it)")
    lines.append(header)
    rejected_by = {o: 0 for o in columns}
    accepted_by = {o: [] for o in columns}
    applied_mutations = set()
    cases = 0
    for m in MUTATIONS + VALID:
        is_valid = m in VALID
        if args.only and m.name != args.only:
            continue
        chosen = choose(m, controls, args)
        if not chosen:
            failures.append("the mutation %s applies to none of the controls" % m.name)
            lines.append("  %-62s %-20s NOT APPLICABLE TO ANY CONTROL" % (m.name, "-"))
            continue
        applied_mutations.add(m.name)
        for control in chosen:
            case = Case(control, random.Random("%s|%s|%s" % (args.seed, m.name, control.name)))
            m.apply(case)
            verdicts = oracles.run(case.data(), case.md if m.markdown else None)
            cases += 1
            cells = []
            for o in columns:
                v = verdicts[o]
                declared = o in m.rejects and o in available
                blind = any(o in s for s, _ in m.blind)
                mark = "REJ" if v.rejected else "acc"
                if v.rejected and declared:
                    mark += "*"
                elif v.rejected and blind:
                    mark += "+"
                elif not v.rejected and blind:
                    mark += "~"
                elif not v.rejected and declared:
                    mark += "!"
                cells.append("%-11s" % mark)
                if v.rejected:
                    rejected_by[o] += 1
                else:
                    accepted_by[o].append(m.name)
            lines.append("  %-62s %-20s %s" % (("valid: " if is_valid else "") + m.name, control.name, " ".join(cells)))
            if is_valid:
                bad = [o for o in columns if verdicts[o].rejected]
                if bad:
                    failures.append("the valid change %s on %s was rejected by %s: %s" % (m.name, control.name, ", ".join(bad), verdicts[bad[0]].messages[:2]))
                continue
            if not any(verdicts[o].rejected for o in columns):
                failures.append("the mutation %s on %s was accepted by every oracle" % (m.name, control.name))
            for o in sorted(m.rejects & available):
                if not verdicts[o].rejected:
                    failures.append("the mutation %s on %s was not rejected by %s, which is declared to reject it" % (m.name, control.name, o))
            for o, wanted in (("structure", m.codes), ("schematron", m.codes_sch)):
                if o in m.rejects and o in available and verdicts[o].rejected and wanted and not wanted <= set(verdicts[o].codes):
                    failures.append("the mutation %s on %s was rejected by %s for %s and not for the declared %s: %s" %
                                    (m.name, control.name, o, sorted(verdicts[o].codes), sorted(wanted), verdicts[o].messages[:2]))
            # the two implementations of each idea must agree where the idea is the same
            if "rng-lxml" in available and "rng-xmllint" in available and verdicts["rng-lxml"].rejected != verdicts["rng-xmllint"].rejected:
                failures.append("the two RELAX NG implementations disagree on %s on %s: lxml %s, xmllint %s" %
                                (m.name, control.name, verdicts["rng-lxml"].rejected, verdicts["rng-xmllint"].rejected))
    lines.append("")
    lines.append("WHAT EACH ORACLE DID NOT SEE (declared blind spots are marked in the table; these are the mutations each accepted)")
    declared = {}
    for m in MUTATIONS:
        for s, key in m.blind:
            for o in s:
                declared.setdefault(o, {})[m.name] = key
    for o in columns:
        seen = sorted(set(accepted_by[o]) - {v.name for v in VALID})
        lines.append("  %s: rejected %d cases, accepted %d mutation cases" % (o, rejected_by[o], len(seen)))
        for name in seen:
            key = declared.get(o, {}).get(name)
            lines.append("    - %-70s %s" % (name, ("declared: " + reason(key)) if key else "not declared"))
    lines.append("")
    lines.append("DEFERRED to the database oracle (extension point): " + "; ".join(n for n, _ in DEFERRED))
    for n, why in DEFERRED:
        lines.append("    - %-62s %s" % (n, why))
    lines.append("")
    lines.append("%d mutations and %d valid changes were applied in %d cases" % (len([m for m in MUTATIONS if m.name in applied_mutations]),
                                                                                len([m for m in VALID if m.name in applied_mutations]), cases))
    if len(MUTATIONS) < 30:
        failures.append("fewer than 30 mutations are defined")
    lines.append("RESULT: %s" % ("every declaration holds" if not failures else "%d declaration(s) do not hold" % len(failures)))
    for f in failures:
        lines.append("  PROBLEM: " + f)
    return (0 if not failures else 1), failures, lines


def main(argv=None):
    ap = argparse.ArgumentParser(description="Apply seeded mutations to the control documents and require the oracles to reject them.")
    ap.add_argument("--controls", default=os.path.join(ROOT, "target", "fixture-documents"))
    ap.add_argument("--report", default=os.path.join(ROOT, "target", "mutation-report.txt"))
    ap.add_argument("--seed", default="11")
    ap.add_argument("--per-mutation", type=int, default=2, help="apply each mutation to this many controls (default 2)")
    ap.add_argument("--all-controls", action="store_true", help="apply each mutation to every control it applies to")
    ap.add_argument("--only", help="run one mutation, by name")
    ap.add_argument("--list", action="store_true", help="list the mutations and what each declares, and stop")
    ap.add_argument("--require-all-oracles", action="store_true", help="fail if an oracle (xmllint) is not available")
    ap.add_argument("--write-mutants", metavar="DIR", help="write the mutated documents into DIR, and run no oracle")
    args = ap.parse_args(argv)
    if args.write_mutants:
        return write_mutants(args)
    if args.list:
        for m in MUTATIONS:
            print("%-62s must be rejected by %-48s blind: %s" % (m.name, ",".join(sorted(m.rejects)), ",".join(sorted({o for s, _ in m.blind for o in s})) or "-"))
        for m in VALID:
            print("%-62s valid change" % m.name)
        return 0
    try:
        status, failures, lines = run(args)
    except sc.SetupError as e:
        print("cannot set up the oracles: %s" % e, file=sys.stderr)
        return 2
    if lines:
        os.makedirs(os.path.dirname(args.report), exist_ok=True)
        with open(args.report, "w", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")
        print("\n".join(lines[-12:]))
        print("report written to %s" % os.path.relpath(args.report, ROOT))
    else:
        for f in failures:
            print("PROBLEM: " + f, file=sys.stderr)
    return status


if __name__ == "__main__":
    sys.exit(main())
