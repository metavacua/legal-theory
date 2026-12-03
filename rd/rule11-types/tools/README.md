# Verifying a generated document

The question these tools answer is mechanical: does a generated XHTML document have the structure that Federal Rule of Civil Procedure 11 specifies, and does
it reflect the state of the paper (signed or unsigned, verified or not, with what contentions, warrants, support and denials)? They do not judge whether a
paper is good, whether a cited authority says what is claimed, or whether any body would accept it.

The checks are independent of the code that built the document: not the composer, not the renderer, and, for the second oracle, not the Java types.

| File | What it is |
|---|---|
| `../spec/rule11-document.rng` | **Oracle 1.** A RELAX NG grammar (ISO/IEC 19757-2, XML syntax) *generated from the Java types by reflection*. Do not edit. |
| `rule11-xhtml.sch` | **Oracle 2, what XPath 1.0 can say.** ISO Schematron, written by hand from the text of the rule: the structure of a paper, and the state it is in. |
| `Schematron.java`, `schematron_check.py` | The two Schematron engines: `java tools/Schematron.java rules.sch document...` runs the ISO pipeline (`../spec/iso-schematron`, the reference XSLT 1.0 stylesheets, unchanged) on the JDK's own XSLT processor; `python3 -I tools/schematron_check.py rules.sch document...` runs the same stylesheets on libxslt through lxml. Same arguments, same output (`path: PASS`, or `path: FAIL (n failed assert(s))` and a line `  - [id] message (at place)` for each), exit status 0, 1 (a document fails) or 2 (cannot run). Two independent XSLT engines, one skeleton: what is independent is the engine, not the Schematron compiler. |
| `structure_check.py` | **Oracle 2, what XPath 1.0 cannot say**, in Python with lxml: the rule's words against the rule's text, the forms of the origins and the numerals, the digest that a signature binds, the Markdown rendition. Also runs the other oracles (`--all`). |
| `mutate.py` | The mutation harness: declared mutations, valid changes and generic mutants (below); writes `target/mutation-report.txt`. |
| `akn_vs_xhtml.py`, `roundtrip.py`, `resolve_refs.py`, `ValidateXsd.java` | The checks of the Akoma Ntoso, a second rendering of the same paper (see "The Akoma Ntoso", below). |
| `check_outline.py` | Checks that every phrase of `spec/rule11-outline.tsv` is verbatim, in order, in `sources/frcp11.txt`. |
| `jing_check.sh` | Part of the build: jing, the reference implementation of RELAX NG, which is not libxml2 (`run.sh` step 5a, `StandardsValidatorsTest`). It downloads a pinned, checksummed jar into `lib/`. |
| `vnu_check.sh` | Optional (`RULE11_OPTIONAL=1`, or `-Drule11.optional=true`): the W3C Nu HTML Checker. It downloads a pinned, checksummed jar into `lib/`. |

All Python is run isolated: `python3 -I tools/structure_check.py ...`. It needs `lxml` (which bundles libxml2 and libxslt) and, for the second build of the RELAX NG implementation, `xmllint`; a test, or a step of `run.sh`, that cannot find one fails and says which (`-Drule11.external=skip`
opts out of the tests, and `README.md` says how).

## The controls

`FixtureDocumentsTest` writes the XHTML (and the Markdown) of six papers into `target/fixture-documents/`: `Fixtures.everyKind()` unsigned and signed,
`Fixtures.smallest()` unsigned and signed, and a paper that states that it has no denials, unsigned and signed (the one alternative of (b)(4) that the
fixtures do not use). Every oracle must accept every control, and the six together contain every node type of the document. `AknOutputTest` writes the
same six as Akoma Ntoso into `target/fixture-documents-akn/`, and `run.sh` copies both to `generated/fixtures/` and checks each Akoma Ntoso control by the OASIS schema in two
implementations and by the Schematron on two engines, so that the state of a paper, unsigned and signed, is shown and checked in the second format too.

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
both builds on every verdict (in an experiment that is not part of the build, on the 7,190 documents that the harness makes with all its cases and every generic mutant, and the six controls: each of the three rejects the same 6,245). Jing found a defect that both libxml2 builds had accepted (an unescaped hyphen in an XML Schema character class), which is why
the second implementation is worth having.

**What the grammar cannot see**, and the oracles that do: white space between elements (RELAX NG ignores it); a comment or an instruction (it ignores them too); that identifiers are unique; that the owner of an
origin is the paper or the paragraph; the form of a numeral and the order of item numbers; that a heading is present (the format makes it optional); what is in
a content or datum span; which spans a sentence has (it says only that a sentence is clauses and a clause is spans); the SHA-256 digest that a signature binds.
**What only the grammar sees**: the attributes of the elements of the envelope (`html`, `head`, `meta`, `title`, `style`, `body`) and the order of `head` and `body`. The Schematron states the paper, which is the `article` and what is
under it, and the envelope only as far as it holds the paper and its title.

## Oracle 2: assertions written from the text of the rule

Oracle 2 is two files, each saying what it can. **`rule11-xhtml.sch`**, ISO Schematron, says what XPath 1.0 can say: the elements and attributes of the format, what each kind of node and of paragraph holds and in what order
(`model-*`, `sentences-of-*`), the headings and their captions, the identifiers, the item numbers, and the state of the paper. **`structure_check.py`** says what XPath 1.0 cannot: it reads files and computes (the rule's
words, the digest), and it uses regular expressions. Every message begins with the provision of Rule 11 that it is a violation of, in the form `Rule 11(b)(2) [b.2.existing]: ...` (Schematron) or
`Rule 11(b)(2) [b.2.existing] rule-span: ...` (Python), and carries a code (`warrant`, `support`, `digest`, ...), which is the `role` of the Schematron assertion and the code of the Python one. The Schematron holds no copy of the text
of the rule, which XPath 1.0 cannot read: the Python reads `sources/frcp11.txt` and `spec/rule11-outline.tsv` at run time. `XhtmlSchematronTest` checks that every assertion has an id and a role, and that its message cites a
provision that the outline has.

* 11(a): after the identity come subdivision (a) and then (b); a signed paper has at least one signer paragraph with a capacity ("attorney of record" or
  "unrepresented party") and the signer's address, e-mail address and telephone number, and no "Unsigned." sentence; an unsigned paper has "Unsigned.", no
  signer paragraph and no "Signed:" sentence; `data-state` agrees with which of these is present; a verification paragraph has an affidavit sentence; the
  digest in the signed sentence has its form (Schematron) and is the SHA-256 of what the signature binds (the Python recomputes it from the XHTML as `spec/xhtml-format.md` defines it).
* 11(b): the lead-in, which is the rule's own words (the Python reads the rule and requires the sentence to be exactly what the rule says between the caption of (b) and paragraph (1), made of the five phrases of the outline in order), then paragraphs (1) to (4) in order; every legal contention has a sentence labelled "Warranted by", and an existing-law warrant names an authority;
  every factual contention under "Evidentiary support" has an "Evidentiary support:" sentence naming an item and states no identification (the rule's two alternatives are exclusive), then, for each item that has one, the author's own means of derivation (a sentence of one content span whose origin names an item that the paragraph cites; the Markdown has it as code), and none under "Specifically so identified"
  has that sentence: it holds its own sentence, which is what identifies it, then only what the signer states of it, each once and in the rule's order, and where the identification is made as a datum and a full stop with no label; a denial is under "Warranted on the evidence" with that sentence, or under "Specifically so identified" with the belief sentence; sentences exist
  only in paragraphs.
* Every rule span has `data-words` and `data-provision` (Schematron), and its words are a verbatim fragment, at word boundaries and ignoring the capital of the first
  letter, of the rule and of the phrase of its provision in the outline (Python; so "Signed" is not accepted for "Unsigned", though "signed" occurs inside "unsigned").
* No text outside spans, no comment or instruction, no white space added in sentences, headings, clauses or spans (a punctuation span may hold single spaces); every origin has a form of
  `spec/xhtml-format.md` (the Python exactly, the Schematron coarsely) and the right owner (the paper's id, or the id of the paragraph the span stands in); numerals have their forms; item numbers ascend
  within a list of paragraphs and are not used twice within a section (the two files both state this, and the captions of the headings).
* The Python also checks that the Markdown rendition beside a document says what the XHTML says, in the same order, and nothing else.

What each kind of node and paragraph holds is written by hand as this oracle's reading of the rule and the format; it is not read from the Java types, so a disagreement between the two shows as a failing control.

A rule cannot have a comment or an instruction as its context: the ISO skeleton does not visit them, so a rule with `context="comment()"` compiles, runs and never fires, on either engine. A comment is tested from its
parent (`not(comment())`), and the mutation `add-a-comment-to-the-document` keeps that honest. The harness reports the assertions of the Schematron that no case of the run made fail, so that an assertion that cannot fire is seen.

## The mutation harness

`python3 -I tools/mutate.py` (after `FixtureDocumentsTest` has written the controls; `RunsToolsTest` runs it). It checks that every oracle accepts every control, then makes defects in copies of the
controls with lxml, of three kinds.

* **Declared mutations** (`--list`) are defects that a person thought of and that no generic operator makes: a signer added to an unsigned paper, a paragraph moved to the wrong subsection, the digest altered, one character
  of the title altered, a rule word replaced by one that is not the rule's, text outside a span, a comment, an origin given another owner, a warrant without its label, and others. Each **declares** the oracles that must reject it
  and the codes of the violations that must be reported (the roles of the Schematron, the codes of the Python), so that a document is not rejected for an accidental reason.
* **Valid changes** are not defects: white space between blocks moved, attributes reordered, one of two signers deleted, an unsigned paper's text edited, the paper renamed consistently, a link added. Every oracle must accept them;
  they show that the oracles are not merely strict.
* **Generic mutants** are made without thought, by eight operators, of every control: each element of the structure deleted, swapped with the next element, renamed (a heading as the next level, any other as a `div`) and given an
  attribute that the format does not have; each attribute deleted and changed (an `x` added); the text of each element that holds only text changed (its first character) and emptied. There are about seven thousand for the six controls
  (the default run takes one in eight of each operator of each control; `--generic-every 1` runs all of them, in some minutes). Every one must be rejected by some oracle, unless it is one that no oracle that reads the structure could see
  (`equivalent()`): a change to what the record says, which only the database cross-check (below) reads, such as the text of a contention in an unsigned paper (a signed paper's digest binds it), an id that no origin names, where a link
  points, the text of the stylesheet, a language tag, a paragraph that the rule lets a paper lack, the order of the details of a contention. The classes are claims and are held both ways: a mutant in a class that some oracle rejects fails the
  run, and so does a mutant that every oracle accepts and that is in no class.

The harness fails if a control is rejected; if a declared mutation is not rejected by every oracle that declares it, or is rejected for another reason than the declared codes; if a valid change is rejected; if a generic mutant is
accepted by every oracle and is not an equivalent one; if the two RELAX NG implementations disagree. Options: `--seed N` (the same seed gives the same mutants; a generic mutant is chosen by its number among those of its operator, from
a number that the seed gives), `--generic-every N` (every Nth generic mutant, 8 by default, 1 for all), `--per-mutation N` or `--all-controls`, `--only NAME` (one declared mutation, and no generic mutant), `--list`, `--write-mutants DIR`
(writes the mutated documents and runs no oracle: the tests that run other programs on them use it).

The report marks each cell of the table of declared mutations `REJ` or `acc`; `*` means the oracle was declared to reject it and did, `!` that it was declared to and did not. It lists, for each oracle, the declared mutations that it
accepted in some case; the generic mutants by operator, and by the oracles that rejected them; and the assertions of the Schematron that no case of the run made fail (a run of all the generic mutants makes each fail).

## The third oracle: the database

`tools/db_check.py <document.xhtml> <data.sqlite> <paper id> [--subset [--topics a,b]]` re-derives what the document must say from the rows of the database that it was made from (the
identity; every contention's text, verbatim; the warrants and their authorities; each item of evidence as the document writes it; which factual contentions are supported and
which are identified; the numbers) and compares. `run.sh` runs it on the paper and, with `--subset`, on each selection; `--subset` also reads the table `contention_reference` (the numbers that the text of a contention names, as the preparer typed them) and fails,
naming the two contentions, when a contention that the selection has names one that it has not. With `--topics` it also reads `fact_topic` and `supports_edge` and works the selection out again from the rows: the factual contentions that carry any of the topics and the legal contentions that
rely on them, less, until none is left to leave out, every contention that names one that is not kept and every legal contention that relies on no kept factual contention (as `UnsignedPaper.restrictedTo` does, written again
and not shared); the selection must hold exactly those. It fails, naming the paragraphs, when a contention text
or an evidence description in the database is altered after the document was written. The denial tables are the one thing it does not read yet (the real paper has none).
It needs a database, which the controls do not have, so the mutation harness does not run it: the hook is in `mutate.py` (read its docstring and `DEFERRED`): add the oracle to
`ORACLES` in `structure_check.py`, give it a `run` like the others, and move the deferred mutations (changes of the record that no structural oracle can see) into the declared
mutations, with the oracle `db` among those that must reject them.

## The Akoma Ntoso

The Akoma Ntoso that `app.Main` writes is the same typed document as the XHTML, in a second format (`../spec/akn-format.md` is its contract). `run.sh` step 5d checks the paper, its two selections and the
six controls (`generated/fixtures/*.akn.xml`, written by `AknOutputTest` beside the XHTML and Markdown that `FixtureDocumentsTest` writes) with programs that do not use the code that wrote them, and prints
what each says in full:

* **The OASIS schema** (`akomantoso30.xsd`, in `lib/akn/`, which is fetched and not committed), by `xmllint` (libxml2) and by `java ValidateXsd.java schema.xsd document...` (the JDK's validator; status 1 if a document is invalid).
* **`../spec/rule11-akn.sch`**, the rules that the schema cannot state, on the two XSLT engines of the XHTML's Schematron (`Schematron.java` and `schematron_check.py`): the eIds by the Naming Convention, the identification
  (the IRIs of the Work, the Expression and the Manifestation, each derived from the elements that the convention says it must correspond to), the structure of (a), in the conclusions, and (b), in the main body, and the state of the
  paper in the markup (a `docStatus`, and a `signature` for each signer of a signed paper).
* **`akn_vs_xhtml.py`**, the words (`akn_vs_xhtml.py --root DIR document...`): for each Akoma Ntoso document it reads the XHTML beside it and requires the same nodes, nesting, headings and numerals, sentences, links (a link of the XHTML is a path from the root of the repository, which is what `--root` is; an `href` is relative to its own file), title, identity and state. The Akoma Ntoso is plain text and
  its own checks do not know the rule's words; the XHTML's are spans that the oracles above check against the rule's text, so what is the same in both is checked. Its tests (`AknXhtmlCrossCheckTest`) change one thing in the Akoma Ntoso at a
  time (a heading, a numeral, a label of a sentence, the contact line, a class, an id, a link, the state, the date) and require each to be found with the node and the aspect.
* **`resolve_refs.py`**: every relative `ref/@href` and the `TLCReference/@href` of the metadata names a file that exists, from the directory of the file that holds it.
* **`roundtrip.py`**: what the repository's original certification says of each contention is what the regenerated file says (text, heading, number, the content words of the warrant, the links of the evidence), and every other difference is in
  `../spec/roundtrip-expected.tsv`. After a change of the paper that changes what it says (the wording of the evidence, the labels of the identity), read the differences that the run prints as NEW and GONE, and, if they are right, write the table
  again: `python3 -I tools/roundtrip.py --write-expected spec/roundtrip-expected.tsv <original> generated/certification.akn.xml`; the diff of the table is the statement of what changed.

## Running it all

    mvn -B -q verify                                          # includes everything above, jing too, except vnu
    python3 -I tools/structure_check.py --all target/fixture-documents/*.xhtml
    python3 -I tools/mutate.py --all-controls --generic-every 1 --seed 7   # every case, in some minutes; target/mutation-report.txt
    tools/jing_check.sh ; tools/vnu_check.sh                  # the Nu HTML Checker is opt-in: mvn -Drule11.optional=true -Dtest=StandardsValidatorsTest test

The Nu HTML Checker finds no error in the controls. It warns ("Section lacks heading") of each paragraph that has no heading, since a paragraph is a `section`,
and of the `h1` of the title inside the identity section; these are advice, counted and not failed.
