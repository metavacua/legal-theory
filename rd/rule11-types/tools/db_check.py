"""Cross-check of a generated XHTML document against the relational database it was made from.

Usage: python3 -I tools/db_check.py <document.xhtml> <data.sqlite> <paper-id> [--subset]

This is the third oracle. It shares no code with the Java that built the document: it re-derives, from the rows of the database alone and from the
format in spec/xhtml-format.md, what every paragraph of the document must contain, and compares. It checks the content that the document takes from the
record (the author's text, the formatted values, which sentences exist, in what order, with what origins and links). It does not check the words of the
rule (the structure checks do), and it does not judge anything.

Full mode (the default): the document is the paper in the database. Every row is present, in order; the identity is the paper's.
Subset mode (--subset): the document is a selection made from the paper: every paragraph must exist in the database and be correct, in order, but
paragraphs may be missing, and the title may differ.

Exit status 0 if the document is what the database says, 1 otherwise; the violations are printed, one per line.
"""
import re
import sqlite3
import sys

from lxml import etree

XH = "http://www.w3.org/1999/xhtml"
NS = {"h": XH}
SENTINEL = "not stated in the source"
MONTHS = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"]
CATEGORY_WORDS = {"PLEADING": "Pleading", "WRITTEN_MOTION": "Written motion", "OTHER_PAPER": "Other paper"}


def date_text(iso):
    y, m, d = (int(x) for x in iso.split("-"))
    return f"{d} {MONTHS[m - 1]} {y}"


def evidence_text(description, retrieved, sha256):
    bits = []
    if retrieved and retrieved not in description:
        bits.append(retrieved)
    if sha256:
        bits.append("SHA-256 " + sha256[:8] + "…")
    return description if not bits else description + " (" + ", ".join(bits) + ")"


def states_already(text, what):
    return re.sub(r"\.$", "", what.strip()) in text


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

    def identifications(self, fid):
        return self.q("SELECT * FROM identification WHERE fact_id = ? ORDER BY id", fid)

    def tables(self):
        return {r[0] for r in self.q("SELECT name FROM sqlite_master WHERE type = 'table'")}


# ---------------------------------------------------------------------------------------------- expectations

def expected_legal(db, c):
    cid = c["id"]
    heading = []
    if c["heading"].strip():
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


def identification_sentences(fid, text, rows):
    out = []
    for j, r in enumerate(rows, 1):
        at = f"{fid}/identification[{j}]"
        if not states_already(text, r["what"]):
            out.append(("SpecificSentence", [("content", at + "/what", r["what"], None)]))
        if r["why_likely"] != SENTINEL:
            out.append(("LikelySentence", [("content", at + "/why", r["why_likely"], None)]))
        if r["plan"] != SENTINEL:
            out.append(("PlanSentence", [("content", at + "/plan", r["plan"], None)]))
    return out


def expected_fact(db, f):
    fid = f["id"]
    ev = db.evidence(fid)
    ids = db.identifications(fid)
    sentences = [("StatementSentence", [("content", f"{fid}/text", f["text"], None)])]
    if ev:
        sentences.append(("SupportSentence", [("datum", f"{fid}/support/{e['id']}", evidence_text(e["description"], e["retrieved"], e["sha256"]), e["source"]) for e in ev]))
        sentences += identification_sentences(fid, f["text"], ids)
        return "SupportedParagraph", f"{f['seq']}.", sentences
    sentences += identification_sentences(fid, f["text"], ids)
    refs = {(r["source_ref"], r["source_href"]) for r in ids if r["source_ref"]}
    if len(refs) == 1:
        label, href = next(iter(refs))
        sentences.append(("IdentifiedAtSentence", [("datum", f"{fid}/source", label, href or None)]))
    return "IdentifiedParagraph", f"{f['seq']}.", sentences


# ---------------------------------------------------------------------------------------------- comparison

def compare(problems, where, actual, expected):
    if actual != expected:
        problems.append(f"{where}: the document has {actual!r} but the database gives {expected!r}")


def check(doc_path, db_path, paper_id, subset):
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
        compare(problems, "identity sentence types", types, ["CategorySentence", "CourtSentence", "ProponentSentence", "DateSentence", "MatterSentence"])
        by = dict(sentences)
        paper_ref = doc.article.get("data-id")
        if not subset:
            compare(problems, "paper id", paper_ref, p["id"])
        owner = paper_ref
        compare(problems, "court", by.get("CourtSentence"), [("datum", f"{owner}/court", p["court"], None)])
        compare(problems, "proponent", by.get("ProponentSentence"), [("content", f"{owner}/proponent", p["proponent"], None)])
        compare(problems, "date", by.get("DateSentence"), [("datum", f"{owner}/date", date_text(p["doc_date"]), None)])
        compare(problems, "matter", by.get("MatterSentence"), [("content", f"{owner}/matter", p["matter"], None)])
        cat = ident.find("h:section/h:p[@data-type='CategorySentence']//h:span[@class='rule']", NS)
        compare(problems, "category word", "".join(cat.itertext()) if cat is not None else None, CATEGORY_WORDS.get(p["category"]))

    # --- (b)(1)
    owner = doc.article.get("data-id")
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
    if not subset:
        present = [x.get("data-id") for n in ("b_3_supported", "b_3_identified") for x in doc.paragraphs_in(n)]
        compare(problems, "(b)(3) the paragraphs are the factual contentions of the paper", sorted(present), sorted(facts))

    # --- (b)(4)
    tables = db.tables()
    denial_rows = db.q("SELECT id FROM denial WHERE paper_id = ?", db.pid) if "denial" in tables else []
    none = doc.paragraphs_in("b_4_none")
    if denial_rows:
        problems.append("the database has denial rows; this check does not yet compare them (extension point)")
    elif p["denials_statement"].strip():
        compare(problems, "(b)(4) statement that there are no denials", [doc.sentences(x) for x in none], [[("StatementSentence", [("content", f"{owner}/denials", p["denials_statement"], None)])]])
    else:
        compare(problems, "(b)(4) says nothing about denials", len(none), 0)
    return problems


def main(argv):
    subset = "--subset" in argv
    args = [a for a in argv if not a.startswith("--")]
    if len(args) != 3:
        print(__doc__)
        return 2
    problems = check(*args, subset)
    print(("FAIL" if problems else "PASS"), "database cross-check of", args[0])
    for p in problems:
        print("  -", p)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
