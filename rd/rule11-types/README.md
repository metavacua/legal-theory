# Rule 11 as data types: a working slice

Status: a working slice. It shows that data types whose structure is derived from the text of Federal Rule of Civil Procedure 11 can hold the repository's own certification, be instantiated as Java objects and as database rows, and generate readable essays on demand. It is not the finished design.

## What to read

| File | What it is |
|---|---|
| `generated/essay.md` (and `.xhtml`) | An essay generated from the typed objects: the facts with their support, the law with its warrants, what remains to be established, the Rule 11(b) representations, the sources. |
| `generated/essay-on-the-record.md`, `generated/essay-on-the-restraint-and-disclosure.md` | The same objects, different selections of topics: essays on demand. |
| `generated/certification.md` | The paper in the order of Rule 11(b) (purpose, legal contentions, factual contentions, denials). |
| `generated/certification.akn.xml` | The same paper as Akoma Ntoso 3.0, written from the typed objects. |
| `generated/*.provenance.tsv` | For every node of every generated document, the ids of the objects it was made from. |
| `mapping.md` | The enumerated mapping of Rule 11 to Java interfaces, classes, enums, records and objects, checked against the verified outline of the rule. |
| `generated/checks.txt` | Output-versus-object checks. |

## How it works

1. `src/resources/rule11-outline.tsv` lists every clause and phrase of the rule, verbatim, with its disposition. `tools/check_outline.py` verifies each phrase against the rule text in `sources/frcp11.txt`, in order, and prints what is left uncovered (only the words "Rule 11").
2. `src/rule11/Rule11.java` holds the Java types. Every type, enum, record and constant carries `@Provision(ids)` naming the phrases it comes from. `MappingReport` reads those annotations by reflection and checks that every modelled phrase is carried, that no external act of a court or party is carried, and that every id exists.
3. `sql/schema.sql` holds the same structure as relational constraints and violation views. `tools/lift.py` loads the repository's hand-built Akoma Ntoso certification into it, asserting that every typing decision is supported by the source and that every contention text is a verbatim part of the source.
4. `Store` builds the typed Java objects from the rows. `Essay` generates documents with a closed node vocabulary: a contention's text is copied unchanged; every other sentence is a template filled from the structure of the record. `Main` checks the output against the objects. `AknWriter` writes Akoma Ntoso; `Differential` applies seeded defects to the database and to the Java objects and requires the same verdicts.

Run `./run.sh` to rebuild and re-run everything (Java 21, Python 3 with lxml, xmllint; the first run downloads the sqlite-jdbc jar from Maven Central).

## What is deliberately not modelled

Rule 11 assigns acts to a court (striking an unsigned paper, determining a violation, sanctioning) and to a movant (not filing within 21 days). These are not modelled as behaviour: eleven phrases of the outline are classed as external acts and `MappingReport` fails if any Java element is derived from one. Their consequences appear only as inert records of events (service, withdrawal, correction) and as the content that a sanctions motion or order must carry. Certifying and signing are human acts: the types record a signature a person supplied and never produce one. Nothing here judges, scores or predicts a decision, and nothing depends on whether any body would accept the product.

## Limits of this slice

* One matter, one paper: the typing of the existing certification. Typing decisions are listed in `tools/lift.py`; the links from a legal contention to the facts it relies on are either shared-source (mechanical) or proposed (marked with a dagger in the essay, awaiting the author's confirmation).
* The record shows which sources a contention cites. It does not check that a cited source says what the contention says, that an authority is good law, or that anything is true.
* Several evidence items are not held in this repository (the session-archive snapshots, the web pages); the record says so.
* Inline links inside a contention's text are not carried into the regenerated Akoma Ntoso (the text is). The Akoma Ntoso metadata block is carried over unchanged from the original.
* The second regime (California Code of Civil Procedure section 128.7) is present only as a regime instance whose wording is not loaded: no primary text of it was read in this build.
