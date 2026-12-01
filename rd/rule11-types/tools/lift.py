"""Lift the repository's hand-built Akoma Ntoso Rule 11(b) certification into the typed relational model.

Usage: python3 -I lift.py <rule-11-certification.akn.xml> <schema.sql> <out.sqlite> <repo-root>

What is MECHANICAL: contention texts, headings, 'Warrant:' and 'Source:' tails, the (b)(2) kind of warrant
(from @refersTo), refs, the SQL blocks (the author's "Query:" or "Queries:" and each block as written), the
preface fields, and the split of each paragraph into contention and tail (asserted to reconstruct the
original paragraph exactly).
What is TYPING DECISIONS written below (the annotation tables), each checked against the source: which
evidence items a paragraph's 'Source:' sentence names and their kinds; their descriptions, which are the
author's own words for them, with no gloss; their dates and digests, which are the author's (every URL,
digest, date and phrase must occur in the source); the authorities named in the text, which the preparer
attaches to a warrant (the report says so); the split of one warrant sentence into two warrants; and which
contention each number that the text of a contention names ("for the reasons in contention 1") is, a legal one
or a factual one (REFERENCES: the report lists each with the words it comes from). Links from
a legal contention to the facts it relies on are of two kinds: SHARED_SOURCE (the two paragraphs cite the
same evidence target: mechanical) and PROPOSED (written by the preparer, flagged, awaiting the author's
confirmation). A number in a text that REFERENCES does not list is not a reference that the model or any check knows.
Nothing in the source is paraphrased: every contention text is a verbatim substring of the source.
"""
import base64
import os
import posixpath
import re
import sqlite3
import sys

from lxml import etree

AKN, SCHEMA, OUT, REPO = sys.argv[1:5]
NS = {"a": "http://docs.oasis-open.org/legaldocml/ns/akn/3.0"}
MATTER_DIR = "docs/court-record/matters/platform-tos-constitutional-limits"
E1 = f"{MATTER_DIR}/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md"
E2 = f"{MATTER_DIR}/evidence/anthropic-fable-5-mythos-5-system-card-safeguards.md"

tree = etree.parse(AKN)
blob = etree.tostring(tree, encoding="unicode")


def flat(el):
    return " ".join("".join(el.itertext()).split())


def from_the_root(href):
    """A link of the data, with the one base that every link of the data has: a path from the root of the repository. The original certification is in the matter's directory, and
    its relative hrefs are relative to that directory; a link with a scheme, a fragment and a path from the root of a server are not files of the repository and are as they are."""
    if href is None or re.match(r"[A-Za-z][A-Za-z0-9+.-]*:", href) or href.startswith(("#", "/")):
        return href
    return posixpath.normpath(posixpath.join(MATTER_DIR, href))


def need(s):
    """Assert that a string used in the typing decisions occurs in the source."""
    if s not in blob and " ".join(s.split()) not in " ".join(blob.split()):
        raise SystemExit(f"TYPING DECISION NOT SUPPORTED BY THE SOURCE: {s!r}")


# ---------------------------------------------------------------------------------------------
# Typing decisions: evidence items (each 'verify' string must occur in the source)
# ---------------------------------------------------------------------------------------------
# The description of an item is the author's own words for it, as they stand in the author's 'Source:' sentence (the preparer adds none: no gloss, nothing the contention
# already says). The date of the two web pages is the author's "with the addresses read on 2026-11-11". An item that the author cites in several sentences ("record-responses.sqlite,
# as in contention 4"; "the archive as above") is described as it is when it is first cited, since the item is one.
EVIDENCE = {
    "EV-E1-F1-2": ("COMPILED_FINDINGS", "findings 1 and 2", E1, "findings 1 and 2", None, None, ["findings 1 and 2"]),
    "EV-CONSUMER-TERMS": ("WEB_PAGE", "consumer terms", "https://www.anthropic.com/legal/consumer-terms", None, "2026-11-11", None,
                          ["consumer terms", "https://www.anthropic.com/legal/consumer-terms", "read on 2026-11-11"]),
    "EV-COMMERCIAL-TERMS": ("WEB_PAGE", "commercial terms", "https://www.anthropic.com/legal/commercial-terms", None, "2026-11-11", None,
                            ["commercial terms", "https://www.anthropic.com/legal/commercial-terms", "read on 2026-11-11"]),
    # The author does not print the PDF's SHA-256 or the day it was saved: the author says that the passages have them ("with its SHA-256, ..."), and the essay of the passages
    # does (E2). The paper does not repeat what another file says, so the item has neither a date nor a digest; the lift checks below that the essay has the digest.
    "EV-SYSCARD-PASSAGES": ("DOCUMENT_EXCERPTS", "the passages quoted from the PDF with its SHA-256, page numbers and extraction method",
                            E2, "the passages quoted from the PDF with its SHA-256, page numbers and extraction method", None, None,
                            ["the passages quoted from the PDF with its SHA-256, page numbers and extraction method"]),
    "EV-E1-F20-21": ("COMPILED_FINDINGS", "findings 20 and 21", E1, "findings 20 and 21", None, None, ["findings 20 and 21"]),
    "EV-E1-F22": ("SECONDARY_STATEMENT", "finding 22", E1, "finding 22", None, None, ["finding 22"]),
    "EV-ARCHIVE-RECORD": ("RECORD_ARCHIVE", "the author's session archive, snapshot record-2026-11-23.sqlite", "ni:///sha-256;XN6wVVdZZ56O-lgwqI4Q8b9hDe6f1UTJYYMQxDj8JGU", "record-2026-11-23.sqlite", None,
                          "5cdeb0555759679e8efa5830a88e10f1bf610dee9fd544c9618310c438fc2465",
                          ["ni:///sha-256;XN6wVVdZZ56O-lgwqI4Q8b9hDe6f1UTJYYMQxDj8JGU", "5cdeb0555759679e8efa5830a88e10f1bf610dee9fd544c9618310c438fc2465"]),
    # the author writes "the table derived from it" ("it" is the snapshot just named); alone, the item names what it is derived from by the author's own noun for the first
    "EV-ARCHIVE-RESPONSES": ("RECORD_ARCHIVE", "the table derived from the archive, record-responses.sqlite", "ni:///sha-256;HXiEsCVAmsMG9Nvi6uGHo8I4T7elDN_ZAkujaXxfqvw", "record-responses.sqlite", None,
                             None,   # the digest is printed in the source (b3_4): it is taken from there below
                             ["ni:///sha-256;HXiEsCVAmsMG9Nvi6uGHo8I4T7elDN_ZAkujaXxfqvw"]),
    "EV-E1-F23": ("COMPILED_FINDINGS", "finding 23", E1, "finding 23", None, None, ["finding 23"]),
    "EV-E1-F3-17": ("COMPILED_FINDINGS", "findings 3 to 17", E1, "findings 3 to 17", None, None, ["findings 3 to 17"]),
    "EV-E1-P5": ("AUTHOR_POSITION", "position 5", E1, "position 5", None, None, ["position 5"]),
}

# the full digest of record-responses.sqlite is printed in the source (b3_4); take it from there
m = re.search(r"record-responses\.sqlite</ref> \(SHA-256 ([0-9a-f]{64})\)", blob)
if not m:
    raise SystemExit("cannot find the SHA-256 of record-responses.sqlite in the source")
e = EVIDENCE["EV-ARCHIVE-RESPONSES"]
EVIDENCE["EV-ARCHIVE-RESPONSES"] = e[:5] + (m.group(1),) + e[6:]
assert base64.urlsafe_b64encode(bytes.fromhex(m.group(1))).decode().rstrip("=") == "HXiEsCVAmsMG9Nvi6uGHo8I4T7elDN_ZAkujaXxfqvw", "the digest and the ni: address of record-responses.sqlite disagree"

# which evidence items each factual paragraph's 'Source:' sentence names
FACT_EVIDENCE = {
    "rule11b3_para_1": ["EV-E1-F1-2", "EV-CONSUMER-TERMS", "EV-COMMERCIAL-TERMS"],
    "rule11b3_para_2": ["EV-SYSCARD-PASSAGES", "EV-E1-F20-21"],
    "rule11b3_para_3": ["EV-E1-F22"],
    "rule11b3_para_4": ["EV-ARCHIVE-RECORD", "EV-ARCHIVE-RESPONSES"],
    "rule11b3_para_5": ["EV-ARCHIVE-RESPONSES"],
    "rule11b3_para_6": ["EV-E1-F23", "EV-ARCHIVE-RECORD"],
    "rule11b3_para_7": ["EV-E1-F3-17"],
    "rule11b3_para_8": ["EV-E1-P5"],
}
# the topics that label a factual contention, by which a selection of the paper is made (a typing decision, by the subject of the contention); a contention may have several
TOPICS = {"rule11b3_para_1": ["restraint"], "rule11b3_para_2": ["disclosure"], "rule11b3_para_3": ["disclosure"],
          "rule11b3_para_4": ["record"], "rule11b3_para_5": ["record"], "rule11b3_para_6": ["record"],
          "rule11b3_para_7": ["testing"], "rule11b3_para_8": ["relationship"],
          "rule11b3_para_9": ["to-be-established"], "rule11b3_para_10": ["to-be-established"],
          # that nothing was disclosed to the author is a contention about disclosure, as well as one that is to be established
          "rule11b3_para_11": ["disclosure", "to-be-established"]}

# authorities named in the legal contentions' own text
AUTHORITIES = {
    "AU-PROGRESS": ("CONSTITUTION", "U.S. Const. art. I, sec. 8, cl. 8", "https://www.archives.gov/founding-docs/constitution-transcript"),
    "AU-BP17200": ("STATUTE", "California Business and Professions Code section 17200", None),
    "AU-1A": ("CONSTITUTION", "the First Amendment", None),
    "AU-CAI2": ("CONSTITUTION", "California Constitution Article I, section 2", None),
}
for _id, (_k, cite, url) in AUTHORITIES.items():
    need(cite if _id != "AU-1A" else "First Amendment")
    if url:
        need(url)

# legal contention kind (a typing decision: the rule lists claims, defenses and other legal contentions)
LEGAL_KIND = {"rule11b2_para_2": "CLAIM", "rule11b2_para_3": "CLAIM"}
# authorities attached to a warrant: (contention, warrant index) -> authority ids. THIS IS THE PREPARER'S TYPING, not the author's: the author writes one 'Warrant:' sentence for a
# contention and names no authority in it; the authorities are the ones that the text of the contention itself cites (checked by need() above), attached to the warrant that
# builds on them. In a document they are the sentence "Existing law: ..." that follows an argument, or the authority of a warrant of existing law. The report says so.
WARRANT_AUTH = {("rule11b2_para_1", 0): ["AU-PROGRESS"], ("rule11b2_para_2", 0): ["AU-BP17200"],
                ("rule11b2_para_3", 0): ["AU-1A", "AU-CAI2"]}

# contention-to-fact links
PROPOSED_EDGES = {
    "rule11b2_para_1": ["rule11b3_para_1", "rule11b3_para_2"],
    "rule11b2_para_2": ["rule11b3_para_2", "rule11b3_para_8"],
    "rule11b2_para_3": ["rule11b3_para_2"],
    "rule11b2_para_4": ["rule11b3_para_3"],
    "rule11b2_para_5": ["rule11b3_para_4", "rule11b3_para_5", "rule11b3_para_6"],
    "rule11b2_para_6": ["rule11b3_para_9", "rule11b3_para_11"],
}

# references between contentions: the text of a contention names another contention of the paper by its number. THIS IS THE PREPARER'S TYPING, not the author's: the author writes the numbers
# in prose ("for the reasons in contention 1"), and the preparer says which kind of contention each number names (the first of these names the legal contention that is numbered 1, the last
# the factual contentions that are numbered 4 and 6) and lists each with the words it comes from, which the lift checks are in the paragraph and name the numbers that are typed; the
# report prints them. The model holds them as data: a selection of the paper leaves out a contention that names one that the selection does not have. A number in a text that is not
# listed here is not a reference that the model or any check knows.
# (the paragraph whose words they are, the kind of the contentions that they name, their numbers, the words)
REFERENCES = [
    ("rule11b2_para_2", "legal", [1], "for the reasons in contention 1"),
    ("rule11b2_para_6", "legal", [1, 2, 3, 4, 5], "the warrants of contentions 1 to 5"),
    ("rule11b3_para_5", "factual", [4], "as in contention 4"),
    ("rule11b3_para_9", "factual", [4, 6], "in contentions 4 and 6"),
]
CONTENTION_TABLE = {"legal": "legal_contention", "factual": "factual_contention"}


def numbers_named(words):
    """The numbers that some words name: '1', '4 and 6', '1 to 5' (a range names each number from the first to the last)."""
    named = []
    for first, last in re.findall(r"(\d+)(?: to (\d+))?", words):
        named += range(int(first), int(last or first) + 1)
    return named


# ---------------------------------------------------------------------------------------------
# Mechanical extraction
# ---------------------------------------------------------------------------------------------
def split_tail(par, marker):
    ps = par.xpath("a:content/a:p", namespaces=NS)
    full = flat(ps[0])
    cut = full.rfind(marker)
    if cut < 0:
        return full, ""
    return full[:cut].rstrip(), full[cut:].strip()


paras = {p.get("eId"): p for p in tree.xpath("//a:paragraph", namespaces=NS)}

E2_TEXT = open(os.path.join(REPO, E2), encoding="utf-8").read()
for eid, (kind, desc, source, locator, retrieved, sha, verify) in EVIDENCE.items():
    for v in verify:
        need(v)
    if eid == "EV-SYSCARD-PASSAGES":
        # the author's words say that the passages have the PDF's SHA-256: the essay of the passages states it, and the certification does not
        assert re.search(r"SHA-256 `[0-9a-f]{64}`", E2_TEXT), "the essay of the system-card passages does not state the SHA-256 of the PDF, which the certification says that it has"
    elif sha:
        need(sha)

con = sqlite3.connect(OUT)
con.executescript(open(SCHEMA, encoding="utf-8").read())

# the regimes that the catalogue of the Java model names (RegimeCatalogue.standard()): Rule 11, California section 128.7 (whose values are not read from the statute),
# and the regime of a paper that both bind, in which the improper-purpose test is the stricter one, the excluded categories are the union, the wording is as well read as
# the less well read of the two, and the safe harbor is the longer of the two periods (Frcp11AndCcp1287)
REGIMES = [('FRCP 11', 'ANY', 21, 'PRIMARY_TEXT'), ('CCP 128.7', 'PRIMARILY', 21, 'SECONDARY_ONLY'), ('FRCP 11 + CCP 128.7', 'ANY', 21, 'SECONDARY_ONLY')]
DISCOVERY = ("DISCLOSURE", "DISCOVERY_REQUEST", "DISCOVERY_RESPONSE", "DISCOVERY_OBJECTION", "DISCOVERY_MOTION")
for regime in REGIMES:
    con.execute("INSERT INTO regime VALUES (?, ?, ?, ?)", regime)
    for cat in DISCOVERY:
        con.execute("INSERT INTO regime_excluded_category VALUES (?, ?)", (regime[0], cat))

# preface
title = flat(tree.xpath("//a:preface//a:docTitle", namespaces=NS)[0])
proponent = flat(tree.xpath("//a:preface//a:docProponent", namespaces=NS)[0])
docdate = tree.xpath("//a:preface//a:docDate/@date", namespaces=NS)[0]
# the paragraph of the preface that begins "Matter:" is the paper's matter, whole and as the author wrote it: it carries the author's disclosure of who drafted the paper
matter = flat(next(p for p in tree.xpath("//a:preface/a:p", namespaces=NS) if flat(p).startswith("Matter:")))
purpose, _ = split_tail(paras["rule11b1_para_1"], " \u0000")
denials, _ = split_tail(paras["rule11b4_para_1"], " \u0000")
con.execute("INSERT INTO paper (id, regime_id, category, title, court, matter, proponent, doc_date, purpose_text, denials_statement, verification, state) "
            "VALUES ('P1', 'FRCP 11', 'OTHER_PAPER', ?, NULL, ?, ?, ?, ?, ?, 'NOT_REQUIRED', 'UNSIGNED')",   # the original names no court: the paper has none (NULL)
            (title, matter, proponent, docdate, purpose, denials or None))

for aid, (kind, cite, url) in AUTHORITIES.items():
    con.execute("INSERT INTO authority VALUES (?, ?, ?, ?)", (aid, kind, cite, url))
for eid, (kind, desc, source, locator, retrieved, sha, verify) in EVIDENCE.items():
    held = 1 if (source.startswith("docs/") and os.path.exists(os.path.join(REPO, source))) else 0
    con.execute("INSERT INTO evidence VALUES (?, ?, ?, ?, ?, ?, ?, ?)", (eid, kind, desc, source, locator, retrieved, sha, held))

# legal contentions and warrants
MODE = {"#extension-of-law": "EXTEND", "#new-law": "ESTABLISH_NEW_LAW"}
report = []
for n in range(1, 7):
    eid = f"rule11b2_para_{n}"
    par = paras[eid]
    text, tail = split_tail(par, " Warrant:")
    heading = flat(par.xpath("a:heading", namespaces=NS)[0])
    assert tail.startswith("Warrant:")
    sentence = tail[len("Warrant:"):].strip()
    con.execute("INSERT INTO legal_contention VALUES (?, 'P1', ?, ?, ?, ?)", (eid, n, LEGAL_KIND.get(eid, "OTHER"), heading or None, text))
    mode = MODE[par.get("refersTo")]
    if eid == "rule11b2_para_2":
        a_part, b_part = sentence.split(", and ", 1)          # 'existing law' + 'a nonfrivolous argument for ...'
        assert a_part == "existing law" and b_part.startswith("a nonfrivolous argument")
        w0 = con.execute("INSERT INTO warrant (legal_contention_id, kind) VALUES (?, 'EXISTING_LAW')", (eid,)).lastrowid
        con.execute("INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES (?, 'ARGUMENT', ?, ?)", (eid, mode, b_part))
        report.append(f"{eid}: the warrant sentence was split into an existing-law warrant and an argument warrant (typing decision): the author's one sentence is two warrants of the model, "
                      "the rule's two alternatives, and its words are kept: the first as 'existing law', the second as the argument")
    else:
        w0 = con.execute("INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES (?, 'ARGUMENT', ?, ?)", (eid, mode, sentence)).lastrowid
    for a in WARRANT_AUTH.get((eid, 0), []):
        con.execute("INSERT INTO warrant_authority VALUES (?, ?)", (w0, a))
        report.append(f"{eid}: PREPARER'S TYPING, not the author's: the authority {a} ({AUTHORITIES[a][1]}), which the text of the contention cites, is attached to the first warrant")

# factual contentions: evidenced and anticipated
ident_report = []
for n in range(1, 12):
    eid = f"rule11b3_para_{n}"
    par = paras[eid]
    text, tail = split_tail(par, " Source:")
    con.execute("INSERT INTO factual_contention (id, paper_id, seq, text) VALUES (?, 'P1', ?, ?)", (eid, n, text))
    for topic in TOPICS[eid]:
        con.execute("INSERT INTO fact_topic (fact_id, topic) VALUES (?, ?)", (eid, topic))
    # The means by which the figures of the contention are derived, as the author wrote them: the author's own lead-in ("Query:" or "Queries:", the last word of the
    # paragraph) and then the text of each sql block, in order, each on a line of its own as in the original. Nothing of the preparer's is added.
    blocks = ["".join(b.itertext()) for b in par.xpath("a:content/a:block", namespaces=NS)]
    derivation_text = None
    if blocks:
        lead = re.search(r"(Quer(?:y|ies):)\Z", flat(par.xpath("a:content/a:p", namespaces=NS)[0]))
        assert lead, f"{eid}: the sql blocks are not announced by the author's own 'Query:' or 'Queries:'"
        assert (lead.group(1) == "Query:") == (len(blocks) == 1), f"{eid}: the author's lead-in {lead.group(1)!r} does not agree with its {len(blocks)} block(s)"
        assert all(b.strip() == b and b for b in blocks), f"{eid}: a sql block has white space at an end or is empty"
        derivation_text = lead.group(1) + "\n" + "\n".join(blocks)
    if eid in FACT_EVIDENCE:
        for k, ev in enumerate(FACT_EVIDENCE[eid]):
            # the queries belong to the link with the archive that they run against (a typing decision: the original says "the archive as above" and "as in contention 4")
            derivation = derivation_text if blocks and ev == ("EV-ARCHIVE-RESPONSES" if eid in ("rule11b3_para_4", "rule11b3_para_5") else "EV-ARCHIVE-RECORD") else None
            con.execute("INSERT INTO fact_evidence VALUES (?, ?, ?)", (eid, ev, derivation))
    else:
        # The contention is specifically so identified by its own sentence ("... are specifically identified as likely to have evidentiary support ..."), which is
        # what the paper shows: the one row keeps where the author says the identification is made (the words after 'Source:'), and says nothing that the author did not write.
        srcref = (tail[len("Source:"):].strip().rstrip(".") if tail.startswith("Source:") else "") or None
        srchref = from_the_root(next((r.get("href") for r in par.xpath(".//a:ref", namespaces=NS) if srcref and flat(r) in srcref), None))
        assert "specifically identified as likely to have evidentiary support" in text, f"{eid}: the contention does not say that it is specifically identified"
        con.execute("INSERT INTO identification (fact_id, source_ref, source_href) VALUES (?, ?, ?)", (eid, srcref, srchref))

# references between contentions: the preparer's typing (REFERENCES), each checked against the words of the paragraph it is in
for frm, kind, numbers, words in REFERENCES:
    need(words)
    assert words in flat(paras[frm].xpath("a:content/a:p", namespaces=NS)[0]), f"{frm}: the words {words!r} are not in the paragraph"
    assert numbers_named(words) == numbers, f"{frm}: the numbers typed, {numbers}, are not the numbers that the words {words!r} name"
    for n in numbers:
        named = con.execute(f"SELECT id FROM {CONTENTION_TABLE[kind]} WHERE paper_id = 'P1' AND seq = ?", (n,)).fetchone()
        assert named, f"{frm}: no {kind} contention is numbered {n}"
        con.execute("INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('P1', ?, ?)", (frm, named[0]))
        report.append(f"{frm}: PREPARER'S TYPING, not the author's: it names the {kind} contention {n} ({named[0]}), in the words {words!r}")

# edges: shared sources (mechanical) and proposals (flagged)
def targets(par):
    return {(r.get("href"), flat(r)) for r in par.xpath(".//a:ref", namespaces=NS) if not r.get("href").startswith(("http", "ni:", "../"))}

shared = set()
for n in range(1, 7):
    lp = paras[f"rule11b2_para_{n}"]
    for m_ in range(1, 12):
        fp = paras[f"rule11b3_para_{m_}"]
        if targets(lp) & targets(fp):
            shared.add((f"rule11b2_para_{n}", f"rule11b3_para_{m_}"))
for l, f in sorted(shared):
    con.execute("INSERT INTO supports_edge VALUES (?, ?, 'SHARED_SOURCE')", (l, f))
for l, fs in PROPOSED_EDGES.items():
    for f in fs:
        if (l, f) not in shared:
            con.execute("INSERT INTO supports_edge VALUES (?, ?, 'PROPOSED')", (l, f))
con.commit()

# ---------------------------------------------------------------------------------------------
# Self-checks of the lift
# ---------------------------------------------------------------------------------------------
orig_texts = {eid: flat(p.xpath("a:content/a:p", namespaces=NS)[0]) for eid, p in paras.items() if p.xpath("a:content/a:p", namespaces=NS)}
for (eid, text) in con.execute("SELECT id, text FROM legal_contention UNION ALL SELECT id, text FROM factual_contention"):
    assert text in orig_texts[eid], f"{eid}: lifted text is not a verbatim prefix of the source paragraph"
n_violations = con.execute("SELECT count(*) FROM v_violation").fetchone()[0]
print("lifted:", {t: con.execute(f"SELECT count(*) FROM {t}").fetchone()[0] for t in
      ("paper", "legal_contention", "warrant", "authority", "factual_contention", "fact_topic", "evidence", "fact_evidence", "identification", "supports_edge", "contention_reference")})
print("edges by basis:", dict(con.execute("SELECT basis, count(*) FROM supports_edge GROUP BY basis").fetchall()))
print("evidence held in the repository:", dict(con.execute("SELECT held_in_repository, count(*) FROM evidence GROUP BY 1").fetchall()))
print("structural violations in the lifted data (v_violation):", n_violations)
for r in report:
    print("note:", r)
con.close()
