"""Mutation harness for the oracles that check a generated Rule 11 document.

Usage: python3 -I tools/mutate.py [--controls DIR] [--report FILE] [--seed N] [--per-mutation N | --all-controls] [--only NAME] [--generic-every N] [--list]
                                  [--require-all-oracles] [--write-mutants DIR]

The oracles are the RELAX NG grammar generated from the Java types (read by lxml and by xmllint), the Schematron rules written by hand from the text of the rule (tools/rule11-xhtml.sch),
and the checks in Python of what XPath 1.0 cannot say (tools/structure_check.py). The harness shows that they can see what they should see. It takes the control documents (the XHTML that
the composer and the renderer make of the test fixtures), checks that every oracle accepts each, and then makes defects in copies of them with lxml, of three kinds.

DECLARED MUTATIONS are defects that a person thought of and that the generic operators cannot make: a signer added to an unsigned paper, the digest that does not bind the content, a rule
word replaced by one that is not the rule's, text outside a span. Each declares the oracles that must reject it and the codes that the Schematron and the Python must give, so that a
document is not "rejected" for an accidental reason. VALID CHANGES are changes that are not defects (white space between blocks moved, attributes reordered, one of two signers deleted,
an unsigned paper's text edited, the paper renamed consistently, a link added): every oracle must accept them, which shows that the oracles are not merely strict.

GENERIC MUTANTS are made without thought, of every control, by eight operators (see generic()): each element of the structure deleted, swapped with the next element, renamed and given an attribute that
the format does not have; each attribute deleted and changed; the text of each element that holds only text changed and emptied. Each must be rejected by some oracle, unless it is one that no
oracle that reads the structure could see (see equivalent()): a change to what the record says, which only the database cross-check reads, or to something that the format leaves free. The classes
of such mutants are claims, and are held both ways: a mutant in a class that some oracle rejects fails the run, as does one that every oracle accepts and that is in no class. There are about six
thousand generic mutants for the six controls; the harness runs a sample, every Nth of each operator of each control (N is --generic-every, 8 by default; the first is chosen by the seed), and
with --generic-every 1 all of them.

The harness fails (exit status 1) if a control is rejected by any oracle, if a declared mutation is not rejected by every oracle that it declares or is rejected for another reason than the
declared one, if a valid change is rejected, if a generic mutant is accepted by every oracle and is not an equivalent one (or is equivalent and is rejected), or if the two RELAX NG implementations
disagree. It writes its report to target/mutation-report.txt, which also names the assertions of the Schematron that no case of the run made fail. --write-mutants DIR writes the declared and
valid cases, and a sample of the generic mutants, as files, and runs no oracle.

EXTENSION POINT (a later wave): the third oracle is the cross-check of a document against the database it was made from, tools/db_check.py. It needs a SQLite file and a paper id, which the
controls do not have, so it is not run here. A mutation of the record, rather than of the document (a changed contention text in an unsigned paper, which no structural oracle can see), is
listed under DEFERRED and is reported as such; when the database oracle is wired in, add it to ORACLES in structure_check.py, give it a run(...) like the others, and move the deferred
mutations into the declared ones, with the oracle "db" among those that must reject them.
"""
import argparse
import copy
import os
import random
import re
import sys
import textwrap
from collections import Counter, namedtuple

from lxml import etree

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)  # python3 -I does not put the script's directory on the path
sys.dont_write_bytecode = True  # the tools directory holds sources only
import structure_check as sc  # noqa: E402

XH = sc.XH
XML = "http://www.w3.org/XML/1998/namespace"
NS = {"h": XH}
RNG = frozenset({"rng-lxml", "rng-xmllint"})
SCH = frozenset({"schematron"})
PY = frozenset({"structure"})

Mutation = namedtuple("Mutation", "name state apply rejects sch py markdown")
MUTATIONS = []
VALID = []


def mutation(name, rejects, state="any", sch=(), py=(), markdown=False):
    """Registers a declared mutation: the oracles that must reject it, and the codes that the Schematron (its roles) and the Python must give."""
    def register(fn):
        MUTATIONS.append(Mutation(name, state, fn, frozenset(rejects), frozenset(sch), frozenset(py), markdown))
        return fn
    return register


def valid(name, state="any"):
    """Registers a change that is not a defect: every oracle must accept the changed document."""
    def register(fn):
        VALID.append(Mutation(name, state, fn, frozenset(), frozenset(), frozenset(), False))
        return fn
    return register


# ---------------------------------------------------------------------------------------------------------------------------- a control being changed

class Case:
    """A copy of one control document, which a mutation changes in place."""

    def __init__(self, control, rng):
        self.root =etree.fromstring(control.data, etree.XMLParser(resolve_entities=False, no_network=True))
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

@mutation("reorder-the-paragraphs-of-b", RNG | SCH, sch={"order"})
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


# ---------------------------------------------------------------------------------------------------------------------------- the state of the paper

@mutation("change-data-state-to-signed", RNG | SCH, state="unsigned", sch={"signed", "state"})
def _state_signed(c):
    c.all("//h:article")[0].set("data-state", "signed")
    return True


@mutation("change-data-state-to-unsigned", RNG | SCH, state="signed", sch={"state", "unsigned"})
def _state_unsigned(c):
    c.all("//h:article")[0].set("data-state", "unsigned")
    return True


@mutation("add-a-signer-to-an-unsigned-paper", RNG | SCH, state="unsigned", sch={"order", "unsigned"})
def _add_signer(c):
    a = c.sec("a")
    a.insert(list(a).index(a.xpath("h:section", namespaces=NS)[0]) + 1, signer_paragraph(c.document_id(), 1))
    return True


@mutation("add-a-signed-sentence-to-an-unsigned-paper", RNG | SCH, state="unsigned", sch={"order", "unsigned"})
def _add_signed(c):
    a = c.sec("a")
    a.insert(list(a).index(a.xpath("h:section", namespaces=NS)[0]) + 1, signed_paragraph(c.document_id()))
    return True


@mutation("add-the-unsigned-sentence-to-a-signed-paper", RNG | SCH, state="signed", sch={"order", "signed"})
def _add_unsigned(c):
    a = c.sec("a")
    a.insert(list(a).index(a.xpath("h:section", namespaces=NS)[0]), unsigned_paragraph())
    return True


@mutation("turn-unsigned-into-signed-words", RNG | SCH | PY, state="unsigned", sch={"unsigned"}, py={"rule-span"})  # "signed" is in "an unsigned paper", but not at a word boundary
def _unsigned_words(c):
    s = c.pick("//h:span[@class='rule'][@data-words='UNSIGNED']")
    if s is None:
        return False
    s.text = "Signed"
    following = s.getnext()
    if following is not None:
        following.text = ":"
    return True


@mutation("delete-every-signer-paragraph", RNG | SCH, state="signed", sch={"signed"})
def _delete_signers(c):
    signers = c.all("//h:section[@data-type='SignerParagraph']")
    if not signers:
        return False
    for s in signers:
        remove(s)
    return True


@mutation("delete-the-capacity-of-a-signer", SCH, state="signed", sch={"signed"})
def _delete_capacity(c):
    s = c.pick("//h:span[@class='rule'][@data-words='ATTORNEY_OF_RECORD' or @data-words='UNREPRESENTED_PARTY']")
    if s is None:
        return False
    previous = s.getprevious()
    remove(s)
    if previous is not None and previous.get("class") == "punctuation":
        remove(previous)
    return True


@mutation("delete-the-email-address-of-a-signer", SCH, state="signed", sch={"signed"})
def _delete_email(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/contact/email')]")
    if s is None:
        return False
    previous = s.getprevious()
    remove(s)
    if previous is not None and previous.get("class") == "punctuation":
        remove(previous)
    return True


@mutation("delete-the-date-of-the-signature", SCH, state="signed", sch={"signed"})
def _delete_signature_date(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/signature/date')]")
    if s is None:
        return False
    remove(s)
    return True


# ---------------------------------------------------------------------------------------------------------------------------- the lead-in of Rule 11(b)

def lead_in_clauses(c):
    """The clauses of the sentence of the lead-in of (b), which is the rule's own words, five phrases and the punctuation between them."""
    return c.all("//h:section[@data-type='LeadInParagraph']/h:p[@data-type='LeadInSentence']/h:span[@data-level='clause']")


def lead_in_rule_spans(c):
    return c.all("//h:section[@data-type='LeadInParagraph']/h:p[@data-type='LeadInSentence']//h:span[@class='rule']")


@mutation("delete-the-lead-in-of-b", RNG | SCH, sch={"order"})
def _delete_lead_in(c):
    lead = c.sec("b_lead")
    if lead is None:
        return False
    remove(lead)
    return True


@mutation("reorder-two-words-of-the-lead-in", SCH | PY, sch={"lead-in"}, py={"lead-in"})
def _reorder_lead_in(c):
    clauses = lead_in_clauses(c)
    if len(clauses) < 3:
        return False
    swap(clauses[1], clauses[2])
    return True


@mutation("delete-the-label-of-the-category", SCH, sch={"order"})
def _delete_category_label(c):
    p = c.pick("//h:p[@data-type='CategorySentence']")
    if p is None:
        return False
    remove(p[0])
    return True


@mutation("delete-the-label-of-the-court", SCH, sch={"order"})
def _delete_court_label(c):
    p = c.pick("//h:p[@data-type='CourtSentence']")
    if p is None:
        return False
    remove(p[0])
    return True


@mutation("give-the-purpose-the-noun-and-not-the-rules-words-as-its-heading", RNG | SCH | PY, sch={"heading"}, py={"heading"})
def _noun_heading(c):
    h = c.pick("//h:section[@data-id='b_1']/h:h3")
    if h is None:
        return False
    rule = h.xpath("h:span[@class='rule']", namespaces=NS)[0]
    rule.text = "Improper purpose"
    return True


@mutation("replace-a-word-of-the-lead-in-by-another-word-of-the-rule", SCH | PY, sch={"lead-in"}, py={"lead-in"})
def _replace_lead_in_word(c):
    spans = lead_in_rule_spans(c)
    if len(spans) < 5:
        return False
    spans[1].text, spans[1].attrib["data-words"], spans[1].attrib["data-provision"] = "the court", "THE_COURT", "b.lead.presenting"
    return True


@mutation("replace-a-word-of-the-lead-in-by-a-word-that-is-not-the-rules", RNG | PY, py={"rule-span", "lead-in"})
def _nonrule_lead_in_word(c):
    spans = lead_in_rule_spans(c)
    if not spans:
        return False
    c.rng.choice(spans).text = "banana"
    return True


@mutation("give-the-lead-in-a-heading", SCH, sch={"heading"})
def _lead_in_heading(c):
    lead = c.sec("b_lead")
    if lead is None:
        return False
    lead.insert(0, make("h3", {}, span("rule", "Signature", data_words="SIGNATURE", data_provision="a.caption")))
    return True


@mutation("put-the-signers-own-words-in-the-lead-in", SCH, sch={"lead-in"})
def _own_words_in_lead_in(c):
    clauses = lead_in_clauses(c)
    if not clauses:
        return False
    clauses[-1].append(span("content", "I certify it", data_origin=c.document_id() + "/inquiry"))
    return True


@mutation("put-the-account-of-the-inquiry-before-the-lead-in", RNG | SCH, sch={"order"})
def _account_before_lead_in(c):
    lead = c.sec("b_lead")
    if lead is None or lead.xpath("h:section[@data-type='InquiryAccountParagraph']", namespaces=NS) == []:
        return False
    first, second = lead.xpath("h:section", namespaces=NS)
    swap(first, second)
    return True


@mutation("move-the-lead-in-after-paragraph-four", RNG | SCH, sch={"order"})
def _lead_in_last(c):
    b, lead = c.sec("b"), c.sec("b_lead")
    if b is None or lead is None:
        return False
    remove(lead)
    b.append(lead)
    return True


@mutation("put-the-lead-in-paragraph-in-another-section", RNG | SCH, sch={"order"})
def _lead_in_paragraph_elsewhere(c):
    paragraph, target = c.pick("//h:section[@data-type='LeadInParagraph']"), c.sec("b_1")
    if paragraph is None or target is None:
        return False
    remove(paragraph)
    target.append(paragraph)
    return True


@mutation("add-a-second-sentence-to-the-lead-in-paragraph", RNG | SCH, sch={"order"})
def _second_sentence_of_lead_in(c):
    p = c.pick("//h:section[@data-type='LeadInParagraph']/h:p")
    if p is None:
        return False
    p.addnext(copy.deepcopy(p))
    return True


@mutation("add-a-second-sentence-to-the-account-of-the-inquiry", RNG | SCH, sch={"order"})
def _second_sentence_of_account(c):
    p = c.pick("//h:section[@data-type='InquiryAccountParagraph']/h:p")
    if p is None:
        return False
    p.addnext(copy.deepcopy(p))
    return True


@mutation("add-a-third-paragraph-to-the-lead-in-section", RNG | SCH, sch={"order"})
def _third_paragraph_of_lead_in(c):
    account = c.pick("//h:section[@data-type='InquiryAccountParagraph']")
    if account is None:
        return False
    extra = copy.deepcopy(account)
    extra.set("data-id", "b_lead_3")
    account.addnext(extra)
    return True


@mutation("give-the-account-of-the-inquiry-another-origin", SCH | PY, sch={"inquiry"}, py={"origin"})
def _account_origin(c):
    s = c.pick("//h:section[@data-type='InquiryAccountParagraph']//h:span[@class='content']")
    if s is None:
        return False
    s.set("data-origin", c.document_id() + "/purpose")
    return True


# ---------------------------------------------------------------------------------------------------------------------------- Rule 11(b)(1) and (b)(2)

@mutation("delete-the-label-of-a-warrant", SCH, sch={"warrant"})
def _delete_warrant_label(c):
    paragraphs = one_warrant(c)
    if not paragraphs:
        return False
    p = c.rng.choice(paragraphs).xpath("h:p[@data-type='ExistingLawSentence' or @data-type='ArgumentSentence']", namespaces=NS)[0]
    remove(p[0])
    return True


@mutation("existing-law-warrant-names-no-authority", SCH, sch={"authority"})
def _no_authority(c):
    p = c.pick("//h:p[@data-type='ExistingLawSentence']")
    if p is None:
        return False
    for s in p.xpath(".//h:span[@class='datum']", namespaces=NS):
        remove(s)
    return True


@mutation("anchors-sentence-names-no-authority", SCH, sch={"authority"})
def _no_anchor(c):
    p = c.pick("//h:p[@data-type='AnchorsSentence']")
    if p is None:
        return False
    for s in p.xpath(".//h:span[@class='datum']", namespaces=NS):
        remove(s)
    return True


# ---------------------------------------------------------------------------------------------------------------------------- Rule 11(b)(3)

@mutation("support-sentence-names-no-item", SCH, sch={"support"})
def _support_no_item(c):
    p = c.pick("//h:p[@data-type='SupportSentence']")
    if p is None:
        return False
    for s in p.xpath(".//h:span[@class='datum']", namespaces=NS):
        remove(s)
    return True


@mutation("move-a-supported-paragraph-to-the-identified-subsection", RNG | SCH | PY, sch={"identified", "item-numbers", "order"}, py={"item-numbers"})
def _move_supported(c):
    p, target = c.pick("//h:section[@data-type='SupportedParagraph']"), c.pick("//h:section[@data-type='IdentifiedSubsection']")
    if p is None or target is None:
        return False
    remove(p)
    target.append(p)
    return True


@mutation("move-an-identified-paragraph-to-the-supported-subsection", RNG | SCH, sch={"order", "support"})
def _move_identified(c):
    p, target = c.pick("//h:section[@data-type='IdentifiedParagraph']"), c.pick("//h:section[@data-type='SupportedSubsection']")
    if p is None or target is None:
        return False
    remove(p)
    target.append(p)
    return True


@mutation("put-a-label-on-the-place-of-an-identification", SCH, sch={"identified"})
def _label_on_the_place(c):
    p = c.pick("//h:p[@data-type='IdentifiedAtSentence']")
    if p is None:
        return False
    label = clause(span("rule", "Specifically so identified", data_words="SPECIFICALLY_SO_IDENTIFIED", data_provision="b.3.identified"), span("punctuation", ":"))
    p.insert(0, label)
    return True


@mutation("give-a-supported-paragraph-an-identification-sentence", RNG | SCH, sch={"order"})
def _identification_in_supported(c):
    source, target = c.pick("//h:p[@data-type='SpecificSentence' or @data-type='LikelySentence' or @data-type='PlanSentence']"), c.pick("//h:section[@data-type='SupportedParagraph']")
    if source is None or target is None:
        return False
    target.append(copy.deepcopy(source))
    return True


@mutation("reorder-the-details-of-an-identification", RNG | SCH, sch={"order"})
def _reorder_details(c):
    paragraphs = [p for p in c.all("//h:section[@data-type='IdentifiedParagraph']")
                  if len(p.xpath("h:p[@data-type='SpecificSentence' or @data-type='LikelySentence' or @data-type='PlanSentence']", namespaces=NS)) >= 2]
    if not paragraphs:
        return False
    first, second = c.rng.choice(paragraphs).xpath("h:p[@data-type='SpecificSentence' or @data-type='LikelySentence' or @data-type='PlanSentence']", namespaces=NS)[:2]
    swap(first, second)
    return True


@mutation("put-the-place-of-an-identification-before-its-details", RNG | SCH, sch={"order"})
def _place_first(c):
    paragraphs = [p for p in c.all("//h:section[@data-type='IdentifiedParagraph']")
                  if p.xpath("h:p[@data-type='IdentifiedAtSentence']", namespaces=NS) and p.xpath("h:p[@data-type='LikelySentence' or @data-type='PlanSentence' or @data-type='SpecificSentence']", namespaces=NS)]
    if not paragraphs:
        return False
    p = c.rng.choice(paragraphs)
    place, first = p.xpath("h:p[@data-type='IdentifiedAtSentence']", namespaces=NS)[0], p.xpath("h:p[@data-type='SpecificSentence' or @data-type='LikelySentence' or @data-type='PlanSentence']", namespaces=NS)[0]
    swap(place, first)
    return True


@mutation("abbreviate-the-digest-of-an-item-of-evidence", SCH, sch={"evidence"})
def _abbreviate_digest(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/support/')][contains(., 'SHA-256 ')]")
    if s is None:
        return False
    s.text = re.sub(r"SHA-256 ([0-9a-f]{8})[0-9a-f]{56}", lambda m: "SHA-256 " + m.group(1) + "\u2026", s.text)
    return True


@mutation("put-the-means-of-derivation-before-the-support", RNG | SCH, sch={"order"})
def _derivation_first(c):
    paragraphs = c.all("//h:section[@data-type='SupportedParagraph' or @data-type='WarrantedDenialParagraph'][h:p[@data-type='DerivationSentence']]")
    if not paragraphs:
        return False
    p = c.rng.choice(paragraphs)
    swap(p.xpath("h:p[@data-type='SupportSentence' or @data-type='WarrantedOnEvidenceSentence']", namespaces=NS)[0], p.xpath("h:p[@data-type='DerivationSentence']", namespaces=NS)[0])
    return True


@mutation("give-an-identified-paragraph-a-means-of-derivation", RNG | SCH | PY, sch={"order", "origin"}, py={"origin"})
def _derivation_in_identified(c):
    source, p = c.pick("//h:p[@data-type='DerivationSentence']"), c.pick("//h:section[@data-type='IdentifiedParagraph']")
    if source is None or p is None:
        return False
    p.append(copy.deepcopy(source))
    return True


@mutation("put-a-label-in-a-means-of-derivation", SCH, sch={"derivation"})
def _label_in_derivation(c):
    p = c.pick("//h:p[@data-type='DerivationSentence']")
    if p is None:
        return False
    p.insert(0, clause(span("rule", "Evidentiary support", data_words="EVIDENTIARY_SUPPORT", data_provision="b.3.support"), span("punctuation", ":")))
    return True


@mutation("end-a-means-of-derivation-with-a-full-stop-of-its-own", SCH, sch={"derivation"})
def _stop_in_derivation(c):
    p = c.pick("//h:p[@data-type='DerivationSentence']")
    if p is None:
        return False
    p.append(clause(span("punctuation", ".")))
    return True


@mutation("give-a-means-of-derivation-an-item-that-its-paragraph-does-not-cite", SCH, sch={"origin"})
def _derivation_of_another_item(c):
    s = c.pick("//h:span[@class='content'][contains(@data-origin, '/derivation/')]")
    if s is None:
        return False
    s.set("data-origin", s.get("data-origin").rpartition("/")[0] + "/EV-NOT-CITED")
    return True


@mutation("give-a-means-of-derivation-the-origin-of-a-support", SCH, sch={"derivation"})
def _derivation_as_support(c):
    s = c.pick("//h:span[@class='content'][contains(@data-origin, '/derivation/')]")
    if s is None:
        return False
    s.set("data-origin", s.get("data-origin").replace("/derivation/", "/support/"))
    return True


@mutation("add-a-support-sentence-to-an-identified-paragraph", RNG | SCH | PY, sch={"identified", "order", "origin"}, py={"origin"})
def _support_in_identified(c):
    source, p = c.pick("//h:p[@data-type='SupportSentence']"), c.pick("//h:section[@data-type='IdentifiedParagraph']")
    if source is None or p is None:
        return False
    p.insert(list(p).index(p.xpath("h:p", namespaces=NS)[0]) + 1, copy.deepcopy(source))
    return True


# ---------------------------------------------------------------------------------------------------------------------------- Rule 11(b)(4)

@mutation("move-a-denial-to-the-other-subsection", RNG | SCH | PY, sch={"denial", "item-numbers", "order"}, py={"item-numbers"})
def _move_denial(c):
    p, target = c.pick("//h:section[@data-type='WarrantedDenialParagraph']"), c.pick("//h:section[@data-type='BeliefDenialsSubsection']")
    if p is None or target is None:
        return False
    remove(p)
    target.append(p)
    return True


@mutation("move-a-belief-denial-to-the-warranted-subsection", RNG | SCH, sch={"denial", "order"})
def _move_belief_denial(c):
    p, target = c.pick("//h:section[@data-type='BeliefDenialParagraph']"), c.pick("//h:section[@data-type='WarrantedDenialsSubsection']")
    if p is None or target is None:
        return False
    remove(p)
    target.append(p)
    return True


@mutation("denial-warranted-on-the-evidence-names-no-item", SCH, sch={"denial"})
def _denial_no_item(c):
    p = c.pick("//h:p[@data-type='WarrantedOnEvidenceSentence']")
    if p is None:
        return False
    for s in p.xpath(".//h:span[@class='datum']", namespaces=NS):
        remove(s)
    return True


# ---------------------------------------------------------------------------------------------------------------------------- sentences and paragraphs

@mutation("change-the-type-of-a-sentence", RNG | SCH, sch={"order"})
def _retype_sentence(c):
    p = c.pick("//h:p[@data-type='SupportSentence']")
    if p is None:
        return False
    p.set("data-type", "WarrantedOnEvidenceSentence")
    return True


@mutation("put-a-sentence-outside-a-paragraph", RNG | SCH, sch={"sentence-place"})
def _sentence_outside(c):
    p = c.pick("//h:section[@data-level='paragraph']/h:p")
    if p is None:
        return False
    paragraph_section = p.getparent()
    remove(p)
    paragraph_section.getparent().insert(list(paragraph_section.getparent()).index(paragraph_section), p)
    return True


@mutation("put-a-paragraph-inside-a-paragraph", RNG | SCH, sch={"sentence-place"})
def _paragraph_in_paragraph(c):
    p = c.pick("//h:section[@data-level='paragraph'][following-sibling::h:section[@data-level='paragraph']]")
    if p is None:
        return False
    nxt = p.getnext()
    remove(nxt)
    p.append(nxt)
    return True


@mutation("change-the-type-of-a-subsection", RNG | SCH | PY, sch={"heading", "order"}, py={"heading"})
def _retype_subsection(c):
    s = c.pick("//h:section[@data-type='SupportedSubsection']")
    if s is None:
        return False
    s.set("data-type", "IdentifiedSubsection")
    return True


@mutation("change-a-data-level", RNG | SCH, sch={"heading", "order", "sentence-place"})
def _change_level(c):
    s = c.pick("//h:section[@data-level='paragraph']")
    if s is None:
        return False
    s.set("data-level", "section")
    return True


# ---------------------------------------------------------------------------------------------------------------------------- the rule's words, spans, text and white space

@mutation("replace-a-rule-word-by-a-non-rule-word", RNG | PY, py={"rule-span"})
def _nonrule_word(c):
    s = c.pick("//h:span[@class='rule']")
    s.text = "banana"
    return True


@mutation("misquote-the-rule-with-a-hyphen-for-a-space", RNG | PY, py={"rule-span"})
def _hyphen_for_space(c):
    s = c.pick("//h:span[@class='rule'][contains(., ' ')]")
    if s is None:
        return False
    s.text = s.text.replace(" ", "-", 1)
    return True


@mutation("change-a-data-provision-to-another-provision", RNG | PY, py={"rule-span"})
def _other_provision(c):
    s = c.pick("//h:span[@class='rule'][@data-provision!='c.6.s1']")
    s.set("data-provision", "c.6.s1")
    return True


@mutation("change-a-data-provision-to-one-that-is-not-in-the-outline", RNG | PY, py={"rule-span"})
def _unknown_provision(c):
    s = c.pick("//h:span[@class='rule']")
    s.set("data-provision", "x.y")
    return True


@mutation("pad-a-rule-span-with-white-space", RNG | SCH | PY, sch={"whitespace"}, py={"whitespace"})
def _pad_rule(c):
    s = c.pick("//h:span[@class='rule']")
    s.text = s.text + " "
    return True


@mutation("double-a-space-in-punctuation", RNG | SCH, sch={"whitespace"})
def _double_space(c):
    s = c.pick("//h:span[@class='punctuation'][contains(., ' ')]")
    s.text = s.text.replace(" ", "  ", 1)
    return True


@mutation("insert-text-outside-a-span", RNG | SCH, sch={"text-outside", "whitespace"})
def _text_in_p(c):
    p = c.pick("//h:p")
    p.text = "stray"
    return True


@mutation("insert-text-in-a-section", RNG | SCH, sch={"text-outside"})
def _text_in_section(c):
    s = c.pick("//h:section")
    s.text = (s.text or "") + "stray"
    return True


@mutation("insert-text-in-a-heading", RNG | SCH, sch={"text-outside", "whitespace"})
def _text_in_heading(c):
    h = c.pick("//h:h1 | //h:h2 | //h:h3 | //h:h4 | //h:h5")
    h.text = "stray"
    return True


@mutation("add-white-space-inside-a-sentence", SCH, sch={"whitespace"})
def _ws_in_p(c):
    p = c.pick("//h:p[count(h:span) >= 2]")
    if p is None:
        return False
    p[0].tail = "\n  "
    return True


@mutation("add-white-space-inside-a-heading", SCH, sch={"whitespace"})
def _ws_in_heading(c):
    h = c.pick("//h:h2[count(h:span) >= 2] | //h:h3[count(h:span) >= 2] | //h:h4[count(h:span) >= 2] | //h:h5[count(h:span) >= 2]")
    if h is None:
        return False
    h[0].tail = " "
    return True


@mutation("add-white-space-inside-a-clause", SCH, sch={"whitespace"})
def _ws_in_clause(c):
    cl = c.pick("//h:span[@data-level='clause'][count(h:span) >= 2]")
    if cl is None:
        return False
    cl[0].tail = " "
    return True


# ---------------------------------------------------------------------------------------------------------------------------- origins

@mutation("use-another-paragraphs-id-as-the-owner-of-an-origin", SCH | PY, sch={"origin"}, py={"origin"})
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


@mutation("use-another-id-as-the-owner-of-a-paper-origin", SCH | PY, sch={"origin"}, py={"origin"})
def _other_paper_owner(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/court') or contains(@data-origin, '/date')]")
    if s is None:
        return False
    s.set("data-origin", "OTHER" + "/" + s.get("data-origin").partition("/")[2])
    return True


@mutation("give-an-origin-a-path-that-is-not-a-form-of-the-format", SCH | PY, sch={"origin"}, py={"origin"})
def _unknown_path(c):
    s = c.pick("//h:span[@class='content' or @class='datum']")
    s.set("data-origin", s.get("data-origin").partition("/")[0] + "/nonsense")
    return True


# ---------------------------------------------------------------------------------------------------------------------------- numerals, item numbers, headings, identifiers

@mutation("break-the-form-of-an-item-numeral", SCH | PY, sch={"numeral"}, py={"numeral"})
def _break_numeral(c):
    s = c.pick("//h:h4/h:span[1][@class='numeral'][contains(., '.')] | //h:h5/h:span[1][@class='numeral'][contains(., '.')]")
    if s is None:
        return False
    s.text = s.text.replace(".", "")
    return True


@mutation("duplicate-an-item-number", SCH | PY, sch={"item-numbers"}, py={"item-numbers"})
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


@mutation("make-item-numbers-descend", SCH | PY, sch={"item-numbers"}, py={"item-numbers"})
def _descend_items(c):
    p = c.pick("//h:section[@data-level='paragraph'][preceding-sibling::h:section[@data-level='paragraph'][h:h4/h:span[1][@class='numeral'] or h:h5/h:span[1][@class='numeral']]]"
               "[h:h4/h:span[1][@class='numeral'] or h:h5/h:span[1][@class='numeral']]")
    if p is None:
        return False
    previous = p.xpath("preceding-sibling::h:section[@data-level='paragraph'][h:h4/h:span[1][@class='numeral'] or h:h5/h:span[1][@class='numeral']][1]", namespaces=NS)[0]
    a, b = p.xpath("(h:h4|h:h5)/h:span[1]", namespaces=NS)[0], previous.xpath("(h:h4|h:h5)/h:span[1]", namespaces=NS)[0]
    a.text, b.text = b.text, a.text
    return True


@mutation("give-a-subdivision-the-wrong-label", SCH | PY, sch={"heading"}, py={"heading"})
def _wrong_label(c):
    s = c.pick("//h:section[@data-id='b_1' or @data-id='b_2' or @data-id='b_3' or @data-id='b_4']/h:h3/h:span[1]")
    s.text = "(b)(5)"
    return True


@mutation("give-a-paragraph-that-is-not-an-item-a-heading", SCH, sch={"heading"})
def _heading_of_a_statement(c):
    h = c.pick("//h:section[@data-type='LegalContentionParagraph']/h:h4")
    target = c.pick("//h:section[@data-type='IdentityParagraph' or @data-type='PurposeParagraph' or @data-type='NoDenialsParagraph']")
    if h is None or target is None:
        return False
    target.insert(0, copy.deepcopy(h))
    return True


@mutation("use-an-id-twice", SCH, sch={"ids"})
def _duplicate_id(c):
    paragraphs = c.all("//h:section[@data-level='paragraph']")
    a, b = c.rng.sample(paragraphs, 2)
    b.set("data-id", a.get("data-id"))
    return True


@mutation("give-a-span-a-class-that-the-format-does-not-have", RNG | SCH, sch={"elements"})
def _unknown_class(c):
    c.pick("//h:span[@class='content']").set("class", "shout")
    return True


@mutation("put-an-element-inside-a-span", RNG | SCH, sch={"elements"})
def _element_in_span(c):
    c.pick("//h:span[@class='content']").append(span("punctuation", "."))
    return True


@mutation("add-a-comment-to-the-document", SCH, sch={"text-outside"})
def _comment(c):
    c.pick("//h:section").insert(0, etree.Comment(" added "))
    return True


@mutation("make-the-title-in-the-head-differ-from-the-title-of-the-paper", SCH, sch={"envelope"})
def _title_differs(c):
    t = c.all("//h:head/h:title")[0]
    t.text = t.text + " (edited)"
    return True


# ---------------------------------------------------------------------------------------------------------------------------- what a signature binds

@mutation("alter-one-character-of-the-title", PY, state="signed", py={"digest"})
def _alter_title(c):
    s = c.pick("//h:h1/h:span")
    s.text = s.text + "!"
    c.all("//h:head/h:title")[0].text = s.text  # the title in the head stays the title of the paper, so that only the binding is broken
    return True


@mutation("alter-the-digest", PY, state="signed", py={"digest"})
def _alter_digest(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/signature/digest')]")
    last = s.text[-1]
    s.text = s.text[:-1] + ("0" if last != "0" else "1")
    return True


@mutation("write-the-digest-without-its-prefix", SCH | PY, state="signed", sch={"digest"}, py={"digest"})
def _digest_prefix(c):
    s = c.pick("//h:span[@class='datum'][contains(@data-origin, '/signature/digest')]")
    s.text = s.text.replace("sha256:", "")
    return True


# ---------------------------------------------------------------------------------------------------------------------------- the Markdown rendition

@mutation("markdown-loses-a-sentence", PY, py={"markdown"}, markdown=True)
def _md_drop(c):
    lines = c.md.split("\n")
    candidates = [i for i, line in enumerate(lines) if line.strip() and not line.startswith("#")]
    if not candidates:
        return False
    del lines[c.rng.choice(candidates)]
    c.md = "\n".join(lines)
    return True


@mutation("markdown-changes-a-heading-level", PY, py={"markdown"}, markdown=True)
def _md_level(c):
    lines = c.md.split("\n")
    candidates = [i for i, line in enumerate(lines) if line.startswith("## ")]
    if not candidates:
        return False
    i = c.rng.choice(candidates)
    lines[i] = "#" + lines[i]
    c.md = "\n".join(lines)
    return True


@mutation("markdown-writes-a-means-of-derivation-as-plain-text", PY, py={"markdown"}, markdown=True)
def _md_not_code(c):
    if "`" not in c.md:
        return False
    c.md = c.md.replace("`", "")
    return True


@mutation("markdown-says-something-more", PY, py={"markdown"}, markdown=True)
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
    ("keep-a-contention-and-drop-the-contention-that-its-text-names", "a selection that has the one and lacks the other is a valid document; the database oracle reads the references that the preparer typed (contention_reference), and DbCheckScriptTest makes this mutant"),
]


# ---------------------------------------------------------------------------------------------------------------------------- the generic mutants

# The elements that the generic operators delete and swap: the pieces of the structure, and not the spans and clauses that a sentence is made of, which are the record's text and the rule's
# words (the declared mutations delete the spans that the rule requires).
STRUCTURE = ("head", "body", "article", "meta", "title", "style", "section", "p", "h1", "h2", "h3", "h4", "h5")
HEADINGS = ("h1", "h2", "h3", "h4", "h5")
ADDED = "data-foo"


def short(attribute):
    """The name of an attribute as a person writes it (xml:lang, and not the name in Clark notation), which is also fit to be part of a file name."""
    name = etree.QName(attribute)
    return ("xml:" if name.namespace == XML else "") + name.localname


def renamed(el):
    """The element with another name: a heading with the name of the next level of heading, any other element a div, which the format does not have."""
    name = etree.QName(el).localname
    el.tag = q(HEADINGS[(HEADINGS.index(name) + 1) % len(HEADINGS)] if name in HEADINGS else "div")


def generic(doc):
    """Every mutant of the document by the generic operators, as (operator, attribute, index of the element, a function that makes the mutant): each element of the structure deleted, and
    swapped with the next element; each element renamed, and given an attribute that the format does not have; each attribute of each element deleted, and changed (an x added); the text
    of each element that holds only text changed (its first character) and emptied."""
    order = [e for e in doc.iter() if isinstance(e.tag, str)]

    def mutant(i, edit):
        def build():
            tree = copy.deepcopy(doc)
            edit([e for e in tree.iter() if isinstance(e.tag, str)][i])
            return tree
        return build

    for i, el in enumerate(order):
        if i > 0 and etree.QName(el).localname in STRUCTURE:
            yield "delete", None, i, mutant(i, remove)
            if el.getnext() is not None and isinstance(el.getnext().tag, str):
                yield "swap", None, i, mutant(i, lambda e: swap(e, e.getnext()))
        yield "rename", None, i, mutant(i, renamed)
        yield "add-attribute", ADDED, i, mutant(i, lambda e: e.set(ADDED, "x"))
        for attribute, value in list(el.attrib.items()):
            yield "delete-attribute", attribute, i, mutant(i, lambda e, a=attribute: e.attrib.pop(a))
            yield "change-attribute", attribute, i, mutant(i, lambda e, a=attribute, v=value: e.set(a, v + "x"))
        if el.text and el.text.strip() and len(el) == 0:
            yield "alter-text", None, i, mutant(i, lambda e: setattr(e, "text", ("X" if e.text[0] != "X" else "Y") + e.text[1:]))
            yield "empty-text", None, i, mutant(i, lambda e: setattr(e, "text", ""))


# What a paper may lack. The rule allows no verification, no legal contention, no statement that there are no denials, and either of the subsections of (b)(3) and of (b)(4); and it
# says one or more of the others, so that one of several may go (a signer only if it is the last, since the signers are numbered).
OPTIONAL = {"VerificationParagraph", "InquiryAccountParagraph", "LegalContentionParagraph", "NoDenialsParagraph", "SupportedSubsection", "IdentifiedSubsection", "WarrantedDenialsSubsection", "BeliefDenialsSubsection"}
ONE_OR_MORE = {"SignerParagraph", "SupportedParagraph", "IdentifiedParagraph", "WarrantedDenialParagraph", "BeliefDenialParagraph"}
OPTIONAL_SENTENCES = {"SpecificSentence", "LikelySentence", "PlanSentence", "IdentifiedAtSentence", "AnchorsSentence", "DerivationSentence", "CourtSentence"}


def equivalent(operator, attribute, el):
    """Why no oracle that reads the structure can see the generic mutant of this element of the original document, or None if some oracle must. The oracles read the structure, the forms,
    the rule's words and, of a signed paper, the digest of the identity and of subdivision (b); the rest is the record's, and only the database cross-check (tools/db_check.py) reads it,
    and what the format leaves free is free. A class is a claim, and the harness holds it both ways: a mutant in a class that some oracle rejects fails the run (the class is too wide),
    and so does a mutant that every oracle accepts and that is in no class (an oracle is missing something)."""
    tag, cls, origin = etree.QName(el).localname, el.get("class"), el.get("data-origin") or ""
    unsigned = el.xpath("boolean(ancestor-or-self::h:article[@data-state='unsigned'])", namespaces=NS)
    outside_digest = unsigned or el.xpath("boolean(ancestor::h:section[@data-id='a'])", namespaces=NS)   # the signature binds the identity and subdivision (b), not (a)
    if tag == "style" and operator in ("alter-text", "empty-text"):
        return "the text of the stylesheet is read by no oracle"
    if attribute == "data-link":
        return "where a link points is free"
    if operator == "change-attribute" and attribute in ("lang", "{%s}lang" % XML):
        return "a language tag with a letter added is another language tag, and the format does not say which language the paper is in"
    if operator == "change-attribute" and attribute == "data-id" and el.get("data-level") in ("paragraph", "subsection"):
        owners = {s.get("data-origin").partition("/")[0] for s in el.xpath("//h:span[@data-origin]", namespaces=NS)}
        return None if el.get("data-id") in owners else "an id that no origin names as its owner is free"
    if operator == "change-attribute" and attribute == "data-origin" and re.search(r"/(authorities|anchors|support)/[^/]+\Z", origin):
        named_by_a_derivation = "/support/" in origin and el.xpath("boolean(ancestor::h:section[@data-level='paragraph']//h:span[@data-origin=$derivation])",
                                                                   derivation=origin.replace("/support/", "/derivation/"), namespaces=NS)
        return None if named_by_a_derivation else "the last part of this origin is an identifier, and another identifier is as good"   # a derivation names the item that is cited as support
    if operator == "alter-text" and cls in ("datum", "content") and outside_digest and not re.search(r"/(signature/digest|title)\Z", origin):
        return "the text is the record's, and no digest binds it"
    if operator == "delete" and tag == "section" and outside_digest:
        kind, same = el.get("data-type"), [s for s in el.getparent() if s.tag == el.tag and s.get("data-type") == el.get("data-type")]
        if kind in OPTIONAL or kind in ONE_OR_MORE and len(same) > 1 and (kind != "SignerParagraph" or el is same[-1]):
            return "the paper may lack it"
    if operator == "delete" and tag == "p" and outside_digest:
        warrants, following = el.getparent().xpath("h:p[@data-type='ExistingLawSentence' or @data-type='ArgumentSentence']", namespaces=NS), el.getnext()
        if el.get("data-type") in OPTIONAL_SENTENCES:
            return "a sentence that the paragraph may lack"
        if el in warrants and len(warrants) > 1 and el is warrants[-1] and (following is None or following.get("data-type") != "AnchorsSentence"):
            return "the last of several warrants: the warrants that are left are numbered in order"
    return None


def sampled(mutants, step, offset):
    """Marks the generic mutants of one control that the harness runs: of each operator, those numbered offset + 1, offset + 1 + step, offset + 1 + 2 step and so on (all of them if step is 1)."""
    seen = Counter()
    for operator, attribute, i, build in mutants:
        seen[operator] += 1
        yield seen[operator] % step == (offset + 1) % step, operator, attribute, i, build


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


def choose(m, controls, args):
    """The controls that the mutation is applied to: those it applies to, in an order that the seed fixes, as many as the arguments say."""
    pool = [c for c in controls if m.state in ("any", c.state)]
    random.Random("%s|%s|pool" % (args.seed, m.name)).shuffle(pool)
    usable = [c for c in pool if m.apply(Case(c, random.Random("%s|%s|%s" % (args.seed, m.name, c.name))))]
    return usable if args.all_controls else usable[:args.per_mutation]


def offset_of(args):
    return sum(map(ord, str(args.seed))) % args.generic_every


def generic_of(control):
    return etree.ElementTree(etree.fromstring(control.data, etree.XMLParser(resolve_entities=False, no_network=True)))


def write_mutants(args):
    """Writes every declared and valid case, and a sample of the generic mutants, as DIR/<name>__<control>.xhtml, and runs no oracle: for the tests that run other tools on them."""
    controls = load_controls(args.controls)
    if not controls:
        print("no control documents in %s: run the JUnit test FixtureDocumentsTest first" % args.controls, file=sys.stderr)
        return 2
    os.makedirs(args.write_mutants, exist_ok=True)
    written = 0

    def write(name, data):
        nonlocal written
        with open(os.path.join(args.write_mutants, name + ".xhtml"), "wb") as f:
            f.write(data)
        written += 1

    for m in MUTATIONS + VALID:
        if args.only and m.name != args.only:
            continue
        for control in choose(m, controls, args):
            case = Case(control, random.Random("%s|%s|%s" % (args.seed, m.name, control.name)))
            m.apply(case)
            write("%s__%s" % (m.name, control.name), case.data())
    for control in controls:
        for taken, operator, attribute, i, build in sampled(generic(generic_of(control)), args.generic_every, offset_of(args)):
            if taken and not args.only:
                write("generic-%s-%d%s__%s" % (operator, i, "-" + short(attribute).replace(":", "-") if attribute else "", control.name),
                      etree.tostring(build().getroot(), xml_declaration=True, encoding="UTF-8"))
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
    columns = [o for o in sc.ORACLES if o in available]
    failures, lines = [], []

    lines.append("Rule 11 documents: the oracles against %d declared mutations, %d valid changes and a sample of the generic mutants" % (len(MUTATIONS), len(VALID)))
    lines.append("seed %s; controls in %s; oracles run: %s" % (args.seed, os.path.relpath(args.controls, ROOT), " ".join(columns)))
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

    lines.append("DECLARED MUTATIONS AND VALID CHANGES (REJ = rejected, acc = accepted; * the oracle was declared to reject it; ! it was declared to, and accepted)")
    lines.append("  %-62s %-20s " % ("mutation", "control") + " ".join("%-11s" % o for o in columns))
    rejected_by = {o: 0 for o in columns}
    accepted_by = {o: set() for o in columns}
    fired = Counter()   # the Schematron's assertions that failed, over every case
    applied, cases = set(), 0
    for m in MUTATIONS + VALID:
        is_valid = m in VALID
        if args.only and m.name != args.only:
            continue
        chosen = choose(m, controls, args)
        if not chosen:
            failures.append("the mutation %s applies to none of the controls" % m.name)
            lines.append("  %-62s %-20s NOT APPLICABLE TO ANY CONTROL" % (m.name, "-"))
            continue
        applied.add(m.name)
        for control in chosen:
            case = Case(control, random.Random("%s|%s|%s" % (args.seed, m.name, control.name)))
            m.apply(case)
            verdicts = oracles.run(case.data(), case.md if m.markdown else None)
            cases += 1
            if "schematron" in available:
                fired.update(verdicts["schematron"].ids)
            cells = []
            for o in columns:
                v = verdicts[o]
                declared = o in m.rejects
                cells.append("%-11s" % (("REJ" if v.rejected else "acc") + ("*" if declared and v.rejected else "!" if declared else "")))
                if v.rejected:
                    rejected_by[o] += 1
                elif not is_valid:
                    accepted_by[o].add(m.name)
            lines.append("  %-62s %-20s %s" % (("valid: " if is_valid else "") + m.name, control.name, " ".join(cells)))
            if is_valid:
                bad = [o for o in columns if verdicts[o].rejected]
                if bad:
                    failures.append("the valid change %s on %s was rejected by %s: %s" % (m.name, control.name, ", ".join(bad), verdicts[bad[0]].messages[:2]))
                continue
            for o in sorted(m.rejects & available):
                if not verdicts[o].rejected:
                    failures.append("the mutation %s on %s was not rejected by %s, which is declared to reject it" % (m.name, control.name, o))
            for o, wanted in (("schematron", m.sch), ("structure", m.py)):
                if o in m.rejects and o in available and verdicts[o].rejected and not wanted <= set(verdicts[o].codes):
                    failures.append("the mutation %s on %s was rejected by %s for %s and not for the declared %s: %s" %
                                    (m.name, control.name, o, sorted(verdicts[o].codes), sorted(wanted), verdicts[o].messages[:2]))
            if "rng-lxml" in available and "rng-xmllint" in available and verdicts["rng-lxml"].rejected != verdicts["rng-xmllint"].rejected:
                failures.append("the two RELAX NG implementations disagree on %s on %s: lxml %s, xmllint %s" %
                                (m.name, control.name, verdicts["rng-lxml"].rejected, verdicts["rng-xmllint"].rejected))
    lines.append("")

    step, offset = args.generic_every, offset_of(args)
    if not args.only:
        by_operator, who, total, run_count = {}, Counter(), 0, 0
        for control in controls:
            doc = generic_of(control)
            order = [e for e in doc.iter() if isinstance(e.tag, str)]
            for taken, operator, attribute, i, build in sampled(generic(doc), step, offset):
                total += 1
                if not taken:
                    continue
                run_count += 1
                verdicts = oracles.run(etree.tostring(build().getroot(), xml_declaration=True, encoding="UTF-8"), None)
                if "schematron" in available:
                    fired.update(verdicts["schematron"].ids)
                rejecting = tuple(o for o in columns if verdicts[o].rejected)
                what = "the generic mutant (%s %s of the element %d, %s, of %s)" % (operator, short(attribute) if attribute else "", i, etree.QName(order[i]).localname, control.name)
                unseeable = equivalent(operator, attribute, order[i])
                row = by_operator.setdefault(operator, Counter())
                row["run"] += 1
                if rejecting and unseeable:
                    failures.append("%s is said to be one that no oracle could see (%s), and %s rejected it" % (what, unseeable, ", ".join(rejecting)))
                elif rejecting:
                    row["rejected"] += 1
                    who[rejecting] += 1
                elif unseeable:
                    row["equivalent"] += 1
                else:
                    failures.append("%s was accepted by every oracle, and is not one that no oracle could see" % what)
                if "rng-lxml" in available and "rng-xmllint" in available and verdicts["rng-lxml"].rejected != verdicts["rng-xmllint"].rejected:
                    failures.append("the two RELAX NG implementations disagree on %s" % what)
        lines.append("GENERIC MUTANTS: " + ("all %d" % total if step == 1 else "%d of the %d (one in %d of each operator of each control, from number %d; --generic-every 1 runs all)"
                                              % (run_count, total, step, offset + 1)))
        lines.append("  %-20s %6s %9s %11s" % ("operator", "run", "rejected", "equivalent"))
        for operator, row in sorted(by_operator.items()):
            lines.append("  %-20s %6d %9d %11d" % (operator, row["run"], row["rejected"], row["equivalent"]))
        lines.append("  rejected by (the oracles that did): " + "; ".join("%s: %d" % (",".join(k), v) for k, v in sorted(who.items(), key=lambda kv: -kv[1])))
        lines.append("")

    lines.append("WHAT EACH ORACLE DID NOT SEE of the declared mutations (the mutations that each accepted in some case)")
    for o in columns:
        lines.append(textwrap.fill("%s: rejected %d cases, accepted %s" % (o, rejected_by[o], ", ".join(sorted(accepted_by[o])) or "none"), width=170, initial_indent="  ", subsequent_indent="      "))
    lines.append("")
    if "schematron" in available and not args.only:
        every = [a.get("id") for a in etree.parse(sc.DEFAULT_SCH).xpath("//sch:assert", namespaces={"sch": "http://purl.oclc.org/dsdl/schematron"})]
        lines.append("ASSERTIONS OF THE SCHEMATRON that a case of this run made fail: %d of %d%s" % (len([a for a in every if fired[a]]), len(every),
                                                                                                   " (a sample of the generic mutants was run; --generic-every 1 runs all)" if step > 1 else ""))
        lines.append(textwrap.fill("no case made fail: " + (", ".join(a for a in every if not fired[a]) or "-"), width=170, initial_indent="  ", subsequent_indent="      "))
        lines.append("")
    lines.append("DEFERRED to the database oracle (extension point): " + "; ".join(n for n, _ in DEFERRED))
    for n, why in DEFERRED:
        lines.append("    - %-62s %s" % (n, why))
    lines.append("")
    lines.append("%d declared mutations and %d valid changes were applied in %d cases" % (len([m for m in MUTATIONS if m.name in applied]), len([m for m in VALID if m.name in applied]), cases))
    if len(MUTATIONS) < 30:
        failures.append("fewer than 30 declared mutations are defined")
    lines.append("RESULT: %s" % ("every declaration holds" if not failures else "%d declaration(s) do not hold" % len(failures)))
    for f in failures:
        lines.append("  PROBLEM: " + f)
    return (0 if not failures else 1), failures, lines


def main(argv=None):
    ap = argparse.ArgumentParser(description="Make defects in the control documents and require the oracles to reject them.")
    ap.add_argument("--controls", default=os.path.join(ROOT, "target", "fixture-documents"))
    ap.add_argument("--report", default=os.path.join(ROOT, "target", "mutation-report.txt"))
    ap.add_argument("--seed", default="11")
    ap.add_argument("--per-mutation", type=int, default=2, help="apply each declared mutation to this many controls (default 2)")
    ap.add_argument("--all-controls", action="store_true", help="apply each declared mutation to every control it applies to")
    ap.add_argument("--generic-every", type=int, default=8, help="run every Nth generic mutant of each operator of each control (default 8; 1 runs all)")
    ap.add_argument("--only", help="run one declared mutation, by name, and no generic mutant")
    ap.add_argument("--list", action="store_true", help="list the declared mutations and what each declares, and stop")
    ap.add_argument("--require-all-oracles", action="store_true", help="fail if an oracle (xmllint) is not available")
    ap.add_argument("--write-mutants", metavar="DIR", help="write the mutated documents into DIR, and run no oracle")
    args = ap.parse_args(argv)
    if args.generic_every < 1:
        ap.error("--generic-every must be at least 1")
    if args.list:
        for m in MUTATIONS:
            print("%-62s must be rejected by %s" % (m.name, ",".join(sorted(m.rejects))))
        for m in VALID:
            print("%-62s valid change" % m.name)
        return 0
    if args.write_mutants:
        return write_mutants(args)
    try:
        status, failures, lines = run(args)
    except sc.SetupError as e:
        print("cannot set up the oracles: %s" % e, file=sys.stderr)
        return 2
    if lines:
        os.makedirs(os.path.dirname(args.report), exist_ok=True)
        with open(args.report, "w", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")
        print("\n".join(lines[-14:]))
        print("report written to %s" % os.path.relpath(args.report, ROOT))
    else:
        for f in failures:
            print("PROBLEM: " + f, file=sys.stderr)
    return status


if __name__ == "__main__":
    sys.exit(main())
