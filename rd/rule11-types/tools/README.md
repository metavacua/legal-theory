# Verifying a generated document

The question these tools answer is mechanical: does a generated XHTML document have the structure that Federal Rule of Civil Procedure 11 specifies, and does
it reflect the state of the paper (signed or unsigned, verified or not, with what contentions, warrants, support and denials)? They do not judge whether a
paper is good, whether a cited authority says what is claimed, or whether any body would accept it.

The checks are independent of the code that built the document: not the composer, not the renderer, and, for the second oracle, not the Java types.

| File | What it is |
|---|---|
| `../spec/rule11-document.rng` | **Oracle 1.** A RELAX NG grammar (ISO/IEC 19757-2, XML syntax) *generated from the Java types by reflection*. Do not edit. |
| `rule11-xhtml.sch` | **Oracle 2, first implementation.** ISO Schematron (XPath 1.0), written by hand from the text of the rule. |
| `Schematron.java`, `schematron_check.py` | The two Schematron engines: `java tools/Schematron.java rules.sch document...` runs the ISO pipeline (`../spec/iso-schematron`, the reference XSLT 1.0 stylesheets, unchanged) on the JDK's own XSLT processor; `python3 -I tools/schematron_check.py rules.sch document...` runs the same stylesheets on libxslt through lxml. Same arguments, same output (`path: PASS`, or `path: FAIL (n failed assert(s))` and a line `  - [id] message (at place)` for each), exit status 0, 1 (a document fails) or 2 (cannot run). Two independent XSLT engines, one skeleton: what is independent is the engine, not the Schematron compiler. |
| `structure_check.py` | **Oracle 2, second implementation**, in Python with lxml; also runs the other oracles (`--all`). |
| `mutate.py` | The mutation harness: 78 seeded mutations and 6 valid changes; writes `target/mutation-report.txt`. |
| `check_outline.py` | Checks that every phrase of `spec/rule11-outline.tsv` is verbatim, in order, in `sources/frcp11.txt`. |
| `jing_check.sh` | Part of the build: jing, the reference implementation of RELAX NG, which is not libxml2 (`run.sh` step 5a, `StandardsValidatorsTest`). It downloads a pinned, checksummed jar into `lib/`. |
| `vnu_check.sh` | Optional (`RULE11_OPTIONAL=1`, or `-Drule11.optional=true`): the W3C Nu HTML Checker. It downloads a pinned, checksummed jar into `lib/`. |

All Python is run isolated: `python3 -I tools/structure_check.py ...`. It needs `lxml` (which bundles libxml2 and libxslt) and, for the second build of the RELAX NG implementation, `xmllint`; a test, or a step of `run.sh`, that cannot find one fails and says which (`-Drule11.external=skip`
opts out of the tests, and `README.md` says how).

## The controls

`FixtureDocumentsTest` writes the XHTML (and the Markdown) of six papers into `target/fixture-documents/`: `Fixtures.everyKind()` unsigned and signed,
`Fixtures.smallest()` unsigned and signed, and a paper that states that it has no denials, unsigned and signed (the one alternative of (b)(4) that the
fixtures do not use). Every oracle must accept every control, and the six together contain every node type of the document.

## Oracle 1: the grammar generated from the types

`StructureExporter` (test scope, `src/test/java/.../verify`) reads the document's records by reflection and nothing else; it never makes an instance and
never calls the composer or a renderer. For each record that implements `Node` it reads the components in order. A component that is a node record is exactly one
child; `Optional<T>` is zero or one; `List<T>` is zero or more, or one or more where the constructor of the record refuses an empty list in that place (the exporter asks it); a sealed interface is a choice of its permitted records; a record
that holds nodes or sentences without being one (such as the group of sentences of one warrant) is inlined where it stands. Anything else (an id, a number, a
span) is data. A type parameter of the root gives one variant of the document for each permitted record of its bound: `Document<UnsignedPart>` is an `article`
with `data-state="unsigned"` that holds the unsigned part, and the signed part can stand only in a signed document.

What a sentence is made of is the same for all of them (`SpanGrammar`): clauses, then spans of one of the five classes, with the attributes the span records
have. The rule's words are read from the constants of `RuleWords` (each with its provision) and the punctuation from `Punctuation`.

`StructureExportTest` writes the grammar into `target/` and fails if the copy committed under `spec/` differs, so a change to the types that is not followed by
a change to the grammar breaks the build. The structure is in the grammar and nowhere else: a table of the same structure, which nothing read, was deleted. To accept a change: `mvn -Dtest=StructureExportTest -Drule11.update=true test`, read the difference, commit it.

The grammar is run by three programs, which are two implementations. `lxml` (libxml2 2.14 bundled) and `xmllint` (libxml2 2.9, the system's) are one implementation family in two builds: they agree because they are the same code at two versions, which
is worth checking and is not independence. **jing is the independent one**: a different implementation, written in Java, sharing no code with libxml2. It runs by default (`tools/jing_check.sh`, in `run.sh` and in the tests), and it agrees with
both builds on every verdict (in an experiment that is not part of the build, on all 354 cases that the harness then had). Jing found a defect that both libxml2 builds had accepted (an unescaped hyphen in an XML Schema character class), which is why
the second implementation is worth having.

**What the grammar cannot see**, and the oracles that do: white space between elements (RELAX NG ignores it); that identifiers are unique; that the owner of an
origin is the paper or the paragraph; the form of a numeral and the order of item numbers; that a heading is present (the format makes it optional); what is in
a content or datum span; which spans a sentence has (it says only that a sentence is clauses and a clause is spans); the SHA-256 digest that a signature binds.

## Oracle 2: assertions written from the text of the rule

Every message begins with the provision of Rule 11 that it is a violation of, in the form `Rule 11(b)(2) [b.2.existing] warrant: ...`, and carries a code
(`warrant`, `support`, `digest`, ...) that is the same in the Schematron (its `role`) and in the Python. `sources/frcp11.txt` and
`spec/rule11-outline.tsv` are read at run time by the Python; the Schematron holds a copy of the rule's text and of the outline's phrases, because XPath 1.0
cannot read a file, and `python3 -I tools/structure_check.py --check-schematron` checks the copy against the files (a JUnit test runs it).

* 11(a): after the identity come subdivision (a) and then (b); a signed paper has at least one signer paragraph with a capacity ("attorney of record" or
  "unrepresented party") and the signer's address, e-mail address and telephone number, and no "Unsigned." sentence; an unsigned paper has "Unsigned.", no
  signer paragraph and no "Signed:" sentence; `data-state` agrees with which of these is present; a verification paragraph has an affidavit sentence; the
  digest in the signed sentence is the SHA-256 of what the signature binds (the Python recomputes it from the XHTML as `spec/xhtml-format.md` defines it).
* 11(b): paragraphs (1) to (4) in order; every legal contention has a sentence labelled "Warranted by", and an existing-law warrant names an authority;
  every factual contention under "Evidentiary support" has an "Evidentiary support:" sentence naming an item, and none under "Specifically so identified"
  has one; a denial is under "Warranted on the evidence" with that sentence, or under "Specifically so identified" with the belief sentence; sentences exist
  only in paragraphs.
* Every rule span has `data-words` and `data-provision`, and its words are a verbatim fragment, at word boundaries and ignoring the capital of the first
  letter, of the rule and of the phrase of its provision in the outline (so "Signed" is not accepted for "Unsigned", though "signed" occurs inside "unsigned").
* No text outside spans; no white space added in sentences, headings, clauses or spans (a punctuation span may hold single spaces); every origin has a form of
  `spec/xhtml-format.md` and the right owner (the paper's id, or the id of the paragraph the span stands in); numerals have their forms; item numbers ascend
  within a list of paragraphs and are not used twice within a section.
* The Python also checks that the Markdown rendition beside a document says what the XHTML says, in the same order, and nothing else.

The Python holds, besides, a table of what each kind of node and paragraph holds (`NODE_MODELS`, `PARAGRAPH_MODELS`). It is written by hand as this oracle's
reading of the rule and the format; it is not read from the Java types, so a disagreement between the two shows as a failing control.

## The mutation harness

`python3 -I tools/mutate.py` (after `FixtureDocumentsTest` has written the controls; `RunsToolsTest` runs it). It checks that every oracle accepts every
control, then applies seeded structural mutations with lxml: a dropped warrant sentence, a paragraph in the wrong subsection, `(b)(2)` and `(b)(3)` swapped,
`(b)(4)` or part (a) deleted, `data-state` changed, a signer added to an unsigned paper, the signer paragraphs of a signed paper deleted, the digest altered,
one character of a contention altered, a rule word replaced by a non-rule word, text outside a span, white space inside a sentence, a provision changed, an
origin deleted or given another owner, sentences reordered, an item number duplicated, "Unsigned." turned into "Signed:", and more (`--list`).

Each mutation **declares** which oracles must reject it, which cannot see it and why, and the codes of the violations that must be reported. The harness
fails if a control is rejected; if a mutation is accepted by every oracle; if a declared oracle does not reject it, or does so for another reason than the
declared codes; if the two RELAX NG implementations disagree. Six *valid* changes (white space between blocks moved, attributes reordered, one of two signers
deleted, an unsigned paper's text edited, the paper renamed consistently, a link added) must be accepted by every oracle: they show that the oracles are not
merely strict. Options: `--seed N` (the same seed gives the same mutants), `--per-mutation N` or `--all-controls`, `--only NAME`, `--list`.

The report marks each cell `REJ` or `acc`; `*` means the oracle was declared to reject it, `~` that it was declared unable to see it, `+` that it was declared
unable and rejected it anyway. A declared blind spot is not a defect of the oracle; an *undeclared* one is, and fails the run.

## The third oracle: the database

`tools/db_check.py <document.xhtml> <data.sqlite> <paper id> [--subset]` re-derives what the document must say from the rows of the database that it was made from (the
identity; every contention's text, verbatim; the warrants and their authorities; each item of evidence as the document writes it; which factual contentions are supported and
which are identified; the numbers) and compares. `run.sh` runs it on the paper and, with `--subset`, on each selection. It fails, naming the paragraphs, when a contention text
or an evidence description in the database is altered after the document was written. The denial tables are the one thing it does not read yet (the real paper has none).
It needs a database, which the controls do not have, so the mutation harness does not run it: the hook is in `mutate.py` (read its docstring and `DEFERRED`): add the oracle to
`ORACLES` in `structure_check.py`, give it a `run` like the others, and move the deferred mutations (changes of the record that no structural oracle can see) into `MUTATIONS`
with `rejects={"db"}`.

## Running it all

    mvn -B -q verify                                          # includes everything above, jing too, except vnu
    python3 -I tools/structure_check.py --all target/fixture-documents/*.xhtml
    python3 -I tools/mutate.py --all-controls --seed 7        # more cases; target/mutation-report.txt
    tools/jing_check.sh ; tools/vnu_check.sh                  # the Nu HTML Checker is opt-in: mvn -Drule11.optional=true -Dtest=StandardsValidatorsTest test

The Nu HTML Checker finds no error in the controls. It warns ("Section lacks heading") of each paragraph that has no heading, since a paragraph is a `section`,
and of the `h1` of the title inside the identity section; these are advice, counted and not failed.
