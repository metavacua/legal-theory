"""Cross-check of a generated XHTML document against the relational database it was made from.

Usage: python3 -I tools/db_check.py <document.xhtml> <data.sqlite> <paper-id> [--subset [--topics a,b]]

This is the third oracle. It shares no code with the Java that built the document: it re-derives, from the rows of the database alone and from the
format in spec/xhtml-format.md, what every paragraph of the document must contain, and compares. It checks the content that the document takes from the
record (the author's text, the formatted values, which sentences exist, in what order, with what origins and links). It does not check the words of the
rule (the structure checks do), and it does not judge anything.

Full mode (the default): the document is the paper in the database. Every row is present, in order; the identity is the paper's.
Subset mode (--subset): the document is a selection made from the paper: every paragraph must exist in the database and be correct, in order, but
paragraphs may be missing, and the title may differ; and no contention that the selection has may name one that it has not (contention_reference: the numbers that the text of a contention
names, as the preparer typed them). With --topics a,b the selection is checked against the topics that the database holds (fact_topic) as well: its factual contentions are those that carry
any of the topics, and its legal contentions are those that rely on one of them (supports_edge), less every contention that names one that is not kept and every legal contention that relies on
no factual contention that is kept, again and again until none is left to leave out.

Exit status 0 if the document is what the database says, 1 otherwise; the violations are printed, one per line.
"""
import argparse
import sqlite3
import sys
from urllib.parse import urlsplit

from lxml import etree

XH = "http://www.w3.org/1999/xhtml"
NS = {"h": XH}
MONTHS = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"]
CATEGORY_WORDS = {"PLEADING": "pleading", "WRITTEN_MOTION": "written motion", "OTHER_PAPER": "other paper"}


def date_text(iso):
    y, m, d = (int(x) for x in iso.split("-"))
    return f"{d} {MONTHS[m - 1]} {y}"


def evidence_text(description, source, held, retrieved, sha256):
    """An item of evidence as the paper shows it: its description and, in parentheses, its address if the repository does not hold it and it is an address that a reader can fetch (a
    content address, ni:, is the digest that the same parentheses print), the day it was read, and its whole SHA-256: what the item has is shown."""
    bits = []
    if not held and urlsplit(source).scheme != "ni":
        bits.append(source)
    if retrieved:
        bits.append("read on " + retrieved)
    if sha256:
        bits.append("SHA-256 " + sha256)
    return description if not bits else description + " (" + ", ".join(bits) + ")"


def capitalised(text):
    """A text that begins a sentence: its first letter is a capital."""
    return text[:1].upper() + text[1:]


# ---------------------------------------------------------------------------------------------- the document

def cls(el):
    return el.get("class")


def spans_of(container):
    """The (class, origin, text, link) of the content and datum spans in order; rule, numeral and punctuation spans are not compared here."""
    out = []
    for s in container.iter("{%s}span" % XH):
        if cls(s) in ("content", "datum"):
            out.append((cls(s), s.get("data-origin"), "".join(s.itertext()), s.get("data-link")))
    return out


def numeral_of(h):
    for s in h.iter("{%s}span" % XH):
        if cls(s) == "numeral":
            return "".join(s.itertext())
    return None


class Doc:
    def __init__(self, path):
        self.root = etree.parse(path).getroot()
        self.article = self.root.find(".//h:article", NS)
        self.nodes = {}
        for sec in self.article.iter("{%s}section" % XH):
            self.nodes[sec.get("data-id")] = sec

    def paragraphs_in(self, node_id):
        node = self.nodes.get(node_id)
        if node is None:
            return []
        return [s for s in node.iter("{%s}section" % XH) if s.get("data-level") == "paragraph"]

    def sentences(self, para):
        return [(p.get("data-type"), spans_of(p)) for p in para.findall("h:p", NS)]

    def heading(self, node):
        found = node.xpath("h:h1|h:h2|h:h3|h:h4|h:h5", namespaces=NS)
        return found[0] if found else None


# ---------------------------------------------------------------------------------------------- the database

class Db:
    def __init__(self, path, paper_id):
        self.c = sqlite3.connect(path)
        self.c.row_factory = sqlite3.Row
        self.pid = paper_id
        self.paper = self.c.execute("SELECT * FROM paper WHERE id = ?", (paper_id,)).fetchone()
        if self.paper is None:
            raise SystemExit(f"no paper {paper_id} in the database")

    def q(self, sql, *args):
        return self.c.execute(sql, args).fetchall()

    def legal(self):
        return self.q("SELECT * FROM legal_contention WHERE paper_id = ? ORDER BY seq", self.pid)

    def facts(self):
        return self.q("SELECT * FROM factual_contention WHERE paper_id = ? ORDER BY seq", self.pid)

    def warrants(self, cid):
        return self.q("SELECT * FROM warrant WHERE legal_contention_id = ? ORDER BY id", cid)

    def authorities(self, warrant_id):
        return self.q("SELECT a.id, a.citation, a.url FROM warrant_authority wa JOIN authority a ON a.id = wa.authority_id WHERE wa.warrant_id = ? ORDER BY wa.rowid", warrant_id)

    def evidence(self, fid):
        return self.q("SELECT e.* FROM fact_evidence fe JOIN evidence e ON e.id = fe.evidence_id WHERE fe.fact_id = ? ORDER BY fe.rowid", fid)

    def derivations(self, fid):
        """The means by which the items of evidence of a contention yield what it states, as the author wrote them: one for each link that has one, in the order of the links."""
        return self.q("SELECT evidence_id, derivation FROM fact_evidence WHERE fact_id = ? AND derivation IS NOT NULL ORDER BY rowid", fid)

    def references(self):
        """The references that the preparer typed between the contentions of the paper: (the id of the contention whose text names, the id of the one it names), in the order of the rows."""
        return [(r["from_id"], r["to_id"]) for r in self.q("SELECT from_id, to_id FROM contention_reference WHERE paper_id = ? ORDER BY rowid", self.pid)]

    def identification(self, fid):
        """The one row of the specific identification of a factual contention, or None: a contention has evidentiary support or is identified."""
        return self.c.execute("SELECT * FROM identification WHERE fact_id = ?", (fid,)).fetchone()

    def tables(self):
        return {r[0] for r in self.q("SELECT name FROM sqlite_master WHERE type = 'table'")}


# ---------------------------------------------------------------------------------------------- expectations

def expected_legal(db, c):
    cid = c["id"]
    heading = []
    if c["heading"] is not None:
        heading = [("content", f"{cid}/heading", c["heading"], None)]
    sentences = [("StatementSentence", [("content", f"{cid}/text", c["text"], None)])]
    for i, w in enumerate(db.warrants(cid), 1):
        auth = db.authorities(w["id"])
        if w["kind"] == "EXISTING_LAW":
            sentences.append(("ExistingLawSentence", [("datum", f"{cid}/warrant[{i}]/authorities/{a['id']}", a["citation"], a["url"]) for a in auth]))
        else:
            sentences.append(("ArgumentSentence", [("content", f"{cid}/warrant[{i}]/argument", w["argument"], None)]))
            if auth:
                sentences.append(("AnchorsSentence", [("datum", f"{cid}/warrant[{i}]/anchors/{a['id']}", a["citation"], a["url"]) for a in auth]))
    return f"{c['seq']}.", heading, sentences


def expected_fact(db, f):
    """The kind, the number and the sentences of the paragraph of a factual contention: with evidence it is supported; without, it is specifically so identified, and
    what the row of the identification states is shown, in the rule's order, once. A contention that has both is a violation, and is reported where the paper is checked."""
    fid = f["id"]
    ev = db.evidence(fid)
    sentences = [("StatementSentence", [("content", f"{fid}/text", f["text"], None)])]
    if ev:
        sentences.append(("SupportSentence", [("datum", f"{fid}/support/{e['id']}", evidence_text(e["description"], e["source"], e["held_in_repository"], e["retrieved"], e["sha256"]), e["source"]) for e in ev]))
        sentences += [("DerivationSentence", [("content", f"{fid}/derivation/{d['evidence_id']}", d["derivation"], None)]) for d in db.derivations(fid)]
        return "SupportedParagraph", f"{f['seq']}.", sentences
    row = db.identification(fid)
    if row is not None:
        if row["what"] is not None:
            sentences.append(("SpecificSentence", [("content", f"{fid}/identification/what", row["what"], None)]))
        if row["why_likely"] is not None:
            sentences.append(("LikelySentence", [("content", f"{fid}/identification/why", row["why_likely"], None)]))
        if row["plan"] is not None:
            sentences.append(("PlanSentence", [("content", f"{fid}/identification/plan", row["plan"], None)]))
        if row["source_ref"] is not None:
            sentences.append(("IdentifiedAtSentence", [("datum", f"{fid}/source", capitalised(row["source_ref"]), row["source_href"])]))
    return "IdentifiedParagraph", f"{f['seq']}.", sentences


# ---------------------------------------------------------------------------------------------- the selection

def selection(db, topics):
    """The factual and the legal contentions that a selection of the paper by these topics keeps, from the rows alone: the factual contentions that carry a topic, and the legal contentions that rely on
    them; then, until no more go, the contentions that name one that is not kept, and the legal contentions that rely on no factual contention that is kept."""
    marks = ",".join("?" * len(topics))
    facts = {r[0] for r in db.q(f"SELECT t.fact_id FROM fact_topic t JOIN factual_contention f ON f.id = t.fact_id WHERE f.paper_id = ? AND t.topic IN ({marks})", db.pid, *topics)}
    edges = db.q("SELECT e.legal_id, e.fact_id FROM supports_edge e JOIN legal_contention l ON l.id = e.legal_id WHERE l.paper_id = ?", db.pid)
    legal = {l for l, f in edges if f in facts}
    kept = facts | legal
    references = db.references()
    while True:
        out = {frm for frm, to in references if frm in kept and to not in kept}
        out |= (legal & kept) - {l for l, f in edges if f in kept}
        if not out:
            return sorted(kept & facts), sorted(kept & legal)
        kept -= out


# ---------------------------------------------------------------------------------------------- comparison

def compare(problems, where, actual, expected):
    if actual != expected:
        problems.append(f"{where}: the document has {actual!r} but the database gives {expected!r}")


def check(doc_path, db_path, paper_id, subset, topics=()):
    doc, db = Doc(doc_path), Db(db_path, paper_id)
    p = db.paper
    problems = []

    # --- the state and the verification
    want_state = p["state"].lower()
    compare(problems, "data-state", doc.article.get("data-state"), want_state)
    has_verification = "a_verification" in doc.nodes
    compare(problems, "verification paragraph present (Rule 11(a))", has_verification, p["verification"] == "VERIFIED")

    # --- the identity
    ident = doc.nodes.get("identity")
    if ident is None:
        problems.append("no identity section")
    else:
        title = [("content", f"{doc.article.get('data-id')}/title", "".join(doc.heading(ident).itertext()), None)] if doc.heading(ident) is not None else []
        if not subset:
            compare(problems, "title", title and title[0][2], p["title"])
        para = ident.find("h:section", NS)
        sentences = doc.sentences(para)
        types = [t for t, _ in sentences]
        compare(problems, "identity sentence types", types, ["CategorySentence"] + (["CourtSentence"] if p["court"] is not None else []) + ["ProponentSentence", "DateSentence", "MatterSentence"])
        by = dict(sentences)
        paper_ref = doc.article.get("data-id")
        if not subset:
            compare(problems, "paper id", paper_ref, p["id"])
        owner = paper_ref
        compare(problems, "court", by.get("CourtSentence"), [("datum", f"{owner}/court", p["court"], None)] if p["court"] is not None else None)
        compare(problems, "proponent", by.get("ProponentSentence"), [("content", f"{owner}/proponent", p["proponent"], None)])
        compare(problems, "date", by.get("DateSentence"), [("datum", f"{owner}/date", date_text(p["doc_date"]), None)])
        compare(problems, "matter", by.get("MatterSentence"), [("content", f"{owner}/matter", p["matter"], None)])
        cat = ident.findall("h:section/h:p[@data-type='CategorySentence']//h:span[@class='rule']", NS)
        compare(problems, "category: the label, and the category in the rule's words", ["".join(c.itertext()) for c in cat], ["The paper", CATEGORY_WORDS.get(p["category"])])

    # --- the lead-in of (b), and the signer's account of the inquiry (NULL: the signer gives none)
    owner = doc.article.get("data-id")
    lead_in = [[("LeadInSentence", [])]]
    if p["inquiry_text"] is not None:
        lead_in.append([("InquiryAccountSentence", [("content", f"{owner}/inquiry", p["inquiry_text"], None)])])
    compare(problems, "(b) the lead-in, and the signer's account of the inquiry", [doc.sentences(x) for x in doc.paragraphs_in("b_lead")], lead_in)

    # --- (b)(1)
    purpose = doc.paragraphs_in("b_1")
    compare(problems, "(b)(1) purpose", [doc.sentences(x) for x in purpose], [[("StatementSentence", [("content", f"{owner}/purpose", p["purpose_text"], None)])]])

    # --- (b)(2)
    legal = {c["id"]: c for c in db.legal()}
    seen = [x.get("data-id") for x in doc.paragraphs_in("b_2")]
    order = [c["id"] for c in db.legal() if c["id"] in seen]
    compare(problems, "(b)(2) paragraphs in the order of their numbers", seen, order)
    if not subset:
        compare(problems, "(b)(2) the paragraphs are the legal contentions of the paper", seen, list(legal))
    for para in doc.paragraphs_in("b_2"):
        cid = para.get("data-id")
        if cid not in legal:
            problems.append(f"(b)(2) paragraph {cid} is not a legal contention of the paper")
            continue
        number, heading, sentences = expected_legal(db, legal[cid])
        h = doc.heading(para)
        compare(problems, f"{cid} number", numeral_of(h), number)
        compare(problems, f"{cid} heading", spans_of(h), heading)
        compare(problems, f"{cid} sentences", doc.sentences(para), sentences)
        compare(problems, f"{cid} type", para.get("data-type"), "LegalContentionParagraph")

    # --- (b)(3)
    facts = {f["id"]: f for f in db.facts()}
    for fid in facts:
        if db.evidence(fid) and db.identification(fid) is not None:
            problems.append(f"{fid} has evidence and is specifically so identified: a contention has evidentiary support or is identified, not both")
    for node_id, want_type in (("b_3_supported", "SupportedParagraph"), ("b_3_identified", "IdentifiedParagraph")):
        seen = [x.get("data-id") for x in doc.paragraphs_in(node_id)]
        order = [f["id"] for f in db.facts() if f["id"] in seen]
        compare(problems, f"{node_id} paragraphs in the order of their numbers", seen, order)
        for para in doc.paragraphs_in(node_id):
            fid = para.get("data-id")
            if fid not in facts:
                problems.append(f"{node_id} paragraph {fid} is not a factual contention of the paper")
                continue
            kind, number, sentences = expected_fact(db, facts[fid])
            compare(problems, f"{fid} is in the subsection of its alternative", kind, want_type)
            compare(problems, f"{fid} number", numeral_of(doc.heading(para)), number)
            compare(problems, f"{fid} sentences", doc.sentences(para), sentences)
    present = [x.get("data-id") for n in ("b_3_supported", "b_3_identified") for x in doc.paragraphs_in(n)]
    if not subset:
        compare(problems, "(b)(3) the paragraphs are the factual contentions of the paper", sorted(present), sorted(facts))

    # --- the references: a contention that the selection has names only contentions that it has
    if subset:
        kept = {x.get("data-id") for x in doc.paragraphs_in("b_2")} | set(present)
        for frm, to in db.references():
            if frm in kept and to not in kept:
                problems.append(f"{frm} names {to}, which the selection does not have: its reader would be sent to a contention that the paper in front of them lacks")

    # --- the selection: the contentions that carry the topics, and the legal contentions that rely on them, less those that name one that is left out
    if topics:
        wanted_facts, wanted_legal = selection(db, topics)
        compare(problems, "the factual contentions of the selection are those that carry the topics " + ", ".join(topics) + ", and name no contention that is left out", sorted(present), wanted_facts)
        compare(problems, "the legal contentions of the selection are those that rely on the contentions that it keeps, and name no contention that is left out",
                sorted(x.get("data-id") for x in doc.paragraphs_in("b_2")), wanted_legal)

    # --- (b)(4)
    tables = db.tables()
    denial_rows = db.q("SELECT id FROM denial WHERE paper_id = ?", db.pid) if "denial" in tables else []
    none = doc.paragraphs_in("b_4_none")
    if denial_rows:
        problems.append("the database has denial rows; this check does not yet compare them (extension point)")
    elif p["denials_statement"] is not None:
        compare(problems, "(b)(4) statement that there are no denials", [doc.sentences(x) for x in none], [[("StatementSentence", [("content", f"{owner}/denials", p["denials_statement"], None)])]])
    else:
        compare(problems, "(b)(4) says nothing about denials", len(none), 0)
    return problems


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("document")
    parser.add_argument("database")
    parser.add_argument("paper")
    parser.add_argument("--subset", action="store_true", help="the document is a selection made from the paper")
    parser.add_argument("--topics", help="with --subset: the comma-separated topics by which the selection was made")
    options = parser.parse_args(argv)
    if options.topics and not options.subset:
        parser.error("--topics describes a selection: it needs --subset")
    problems = check(options.document, options.database, options.paper, options.subset, options.topics.split(",") if options.topics else ())
    print(("FAIL" if problems else "PASS"), "database cross-check of", options.document)
    for p in problems:
        print("  -", p)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
