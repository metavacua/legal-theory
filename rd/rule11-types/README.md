# Rule 11 as data types

Federal Rule of Civil Procedure 11 says what a paper presented to a court is made of: who signs it and what that signature says, what the signer certifies, and in what
order. This project takes the text of the rule as the specification of a data type, and builds three things from it: Java types whose structure is the rule's, a relational
database with the same structure, and, from either, the paper itself as a document, in Markdown, XHTML and Akoma Ntoso. A paper that is not built as the rule says cannot
be built; a document that does not have the structure the rule says is rejected by checks that are not the code that wrote it.

It does not judge a paper, score it, or predict how any body would decide. It holds what a governor, a judge, a jury or a legislature would need in order to judge, and stops there.

## What to read

| File | What it is |
|---|---|
| `generated/certification.md` | The repository's Rule 11(b) certification, read from the database and written by the typed objects: identity, subdivision (a) (unsigned), then (b): the lead-in of the rule, and (b)(1) to (b)(4). Also `.xhtml` and `.akn.xml`. |
| `generated/certification-on-the-record.*`, `generated/certification-on-the-restraint-and-disclosure.*` | The same paper restricted to the factual contentions of a topic and the legal contentions that rely on them, without any contention that names one that the selection lacks: essays on demand. |
| `generated/fixtures/` | Six control papers with placeholder data, unsigned and signed, in Markdown, XHTML and Akoma Ntoso, to show the two states and every kind of part. |
| `generated/checks.txt` | The output of every independent check of what was written, each in full except the mutation harness, which prints its verdict and writes its report to `target/mutation-report.txt`. |
| `mapping.md` | The enumerated mapping of Rule 11 to Java interfaces, classes, records, enums and constants, generated from the annotations of the compiled classes. |
| `DESIGN.md` | What was wrong the first two times, what was measured, the rule for code, the design. |
| `spec/` | The rule's outline (`rule11-outline.tsv`, every phrase verbatim), the formats of the XHTML and the Akoma Ntoso, the RELAX NG grammar generated from the types, the Schematron rules, and the table of what the regenerated Akoma Ntoso is known not to say as the original certification says it (`roundtrip-expected.tsv`). |
| `sql/schema.sql` | The same structure as relational constraints, triggers and violation views. |

## How it works

* `src/main/java/io/github/metavacua/rule11/` holds the model. `rule` has the outline of the rule as an enum, `ProvisionId`, `@Provision`, with which a type or a constant names the phrase of the rule that it is made from, and `@NotInRule`, which a type of a document that no phrase of the rule asks for (the proponent, the date and the matter of the paper,
  the date and digest of a signing, the means of derivation, where an identification is made, the statement that a paper has no denials, the signer's account of the inquiry) uses to say so, with its reason: a test fails on a node or a sentence of a document that has neither, and `mapping.md` lists the exceptions. A phrase is "carried" if some type or constant is annotated with its id, and no more than that.
  `domain` is what the rule talks about: a `Paper<R extends Regime>` is an `UnsignedPaper` or a `SignedPaper`; its body has the purpose, the legal contentions (each warranted by existing law or by a nonfrivolous
  argument, at least one), the factual contentions (each with evidentiary support or specifically identified as likely to have it), the denials (each warranted on the evidence or specifically identified as based on belief
  or a lack of information). `document` is the paper that the rule specifies, as types: one record per kind of part, section, subsection, paragraph and sentence, and spans of text that have one of five sources. `compose`
  is the only place that turns the first into the second. `render` writes a document; `persistence.sqlite` stores a paper; `app` wires them.
* "At least one" is a `java.util.List` that the constructor will not leave empty. Signing is a method of `UnsignedPaper`, so a signed paper cannot be signed again; the document of a signed paper has a different type
  from the document of an unsigned one. The system never produces a signature: it records the one a person supplied.
* The rule's acts of a court, a movant or a signer (striking an unsigned paper, deciding a violation, sanctioning, signing) are not behaviour of the model. Eleven phrases of the outline are classed as external acts, and a test
  fails if any Java element is derived from one.
* Subdivision (b) begins with what the rule says before paragraph (1): "By presenting to the court a pleading, ... an attorney or unrepresented party certifies that to the best of the person's knowledge, information, and belief,
  formed after an inquiry reasonable under the circumstances:". The document has it as its own section (`b_lead`, with no number and no caption, as the rule gives it none), one sentence made of the rule's words and punctuation and nothing
  else, and, if the signer gives an account of the inquiry, a second paragraph that is the signer's own text; the rule does not ask for the account, and the model does not weigh it.
* The means by which an item of evidence yields the figures of a contention (a query) follows the support, as the author wrote it, one sentence for each item that has one. The rule asks for the support and not for the means, and the type of the
  sentence says so; the Markdown writes it as code, the XHTML as preformatted text, and the Akoma Ntoso as a `block` named `sql`, as the original certification has it.

## Run it

```
./run.sh
```

It checks the outline against the rule's text, builds with compiler warnings as errors and runs every test, lifts the repository's certification into SQLite (`tools/lift.py`), writes the paper and two selections from
the database (`app.Main`), and runs the independent checks listed below. `RULE11_OPTIONAL=1 ./run.sh` adds the W3C Nu HTML Checker, a larger pinned download that checks the HTML and not the structure.

### What it needs

Everything that is not the JDK, and what it is for. A test or a step that cannot find one of these FAILS and says which, and how to opt out; none is skipped silently (see below).

| Needs | For |
|---|---|
| A JDK 21 (not a JRE) and Maven (`MVN=/path/to/mvn` if it is not on the PATH) | The build, with `-Xlint:all -Werror`. The tests use the JDK's own tools: its compiler API (the "must not compile" tests, and the rules about the source), `jdeps` (the dependency rule) and the source launcher (`java tools/Schematron.java`, `tools/ValidateXsd.java`). |
| Python 3 with `lxml` | The scripts in `tools/`, run isolated (`python3 -I`): the independent checks of the generated documents, the mutation harness, the lifting of the certification into SQLite, the comparison with the original. lxml bundles libxml2 and libxslt. |
| `xmllint` (libxml2) | The Akoma Ntoso schema and the RELAX NG grammar by a second build of libxml2 (the one that lxml bundles is another). |
| `bash`, `curl`, `sha256sum` and the usual coreutils (with `sha512sum` and `tar` for the Nu HTML Checker) | `run.sh`, and the scripts that fetch pinned, checksummed downloads (`tools/jing_check.sh`, `tools/vnu_check.sh`); `curl` also fetches the OASIS schema. |
| The network, once | Maven Central (the build's dependencies and plugins, and the jars of jing and isorelax), `docs.oasis-open.org` (the OASIS schema `akomantoso30.xsd`, kept in `lib/`, which is not committed), and, only for `RULE11_OPTIONAL=1`, `registry.npmjs.org` (the Nu HTML Checker). |

The third-party code that the project depends on is in `pom.xml`, and there are two: **`sqlite-jdbc`**, at run time only, which `DriverManager` loads for `jdbc:sqlite:` URLs (the JDK has `java.sql`, the API, and ships no database or driver); and **JUnit**, for tests
(the JDK has no test framework). Nothing else is on the class path: the JDK does what ArchUnit, a Schematron library and a source lexer did (`jdeps`, XSLT 1.0, javac's own parser). **jing** (the reference implementation of RELAX NG, the one implementation here that shares
no code with libxml2) and the **Nu HTML Checker** are programs that the checks run, not dependencies: each is a pinned, checksummed download into `lib/`, and jing runs by default because it is the independent check of the grammar.

### When a program is missing

The tests that run `python3`, `xmllint` or jing fail, with a message that names the program, when it is missing: a check that is skipped when its program is missing is not a check. To run what the JDK alone can run, opt out knowingly:
`mvn -B verify -Drule11.external=skip`. The tests that need a missing program are then skipped, and the end of the run says, on standard error, how many did not run and for want of what. The other two system properties that Maven passes to the tests are
`-Drule11.optional=true` (also run the Nu HTML Checker) and `-Drule11.update=true` (write the generated grammar under `spec/` from the types: `mvn -Dtest=StructureExportTest -Drule11.update=true test`); the `pom.xml` documents all three.

## What is checked

* **The compiler**, with `-Xlint:all -Werror`: the structure is in the types, and the switches over the sealed alternatives have no `default`.
* **Every test of `mvn verify`**: every invariant of every record; each "this must not compile" claim, by javac's diagnostic key and line, with a twin that compiles; the dependency rule and the shape of the types (read from the bytecode by the JDK's own `jdeps`, and by reflection), and three rules about the source (read by javac's own parser: no `default` in a switch over a sealed type, no `null` in the model, and no copy of a collection that is not preceded by a null check of it by name); the mapping of the rule to Java; the database
  against the model (each seeded defect must be refused, or accepted, by both).
* **The generated documents, by checks that do not use the code that wrote them**: a RELAX NG grammar generated from the Java types, run by lxml and `xmllint` (two builds of one implementation, libxml2) and by jing (another implementation, which shares no code with libxml2); a Schematron written by hand from
  the text of the rule, which states the structure of a paper and the state that it is in (that the state, unsigned or signed, is the one its parts show) as far as XPath 1.0 can; a short Python check of what XPath 1.0 cannot say, which verifies that every word of the rule used in a document is a verbatim fragment of the
  rule, that every span says where its text came from, and that the SHA-256 that a signature binds can be recomputed from the XHTML; and a cross-check against the database. A mutation harness makes defects in the controls: each of the
  declared defects must be rejected by the oracles that it names, and for the reason that it names; each of six valid changes must be accepted; and each of about seven thousand generic mutants (every element deleted, swapped, renamed and given an
  attribute that the format does not have; every attribute deleted and changed; every text changed and emptied) must be rejected by some oracle, or be a change that no oracle that reads the structure could see.
* **Akoma Ntoso**, which is the same paper in a second format and has plain text where the XHTML has spans of the rule's words: the OASIS schema in two implementations (the JDK and libxml2); the Schematron rules that the schema cannot state (on two XSLT engines,
  below), which state the eIds by the Naming Convention, the identification, the state of the paper in the markup (`docStatus`, `signature`) and the structure of (a) and (b); **the words, by comparison with the XHTML** beside it (`tools/akn_vs_xhtml.py`): every node, heading,
  numeral, sentence and link of the Akoma Ntoso is the one the XHTML has, so that what the oracles of the rule have checked in the XHTML is checked in the Akoma Ntoso (a heading changed to another, a numeral to another, a label of a sentence, the contact line,
  the digest are each found); that every relative reference resolves, from the directory of the file; and that what the repository's original certification says is what the regenerated file says, as far as it is compared (below).
* **Schematron on two XSLT engines.** ISO Schematron is a pipeline of XSLT 1.0 stylesheets, and the JDK has an XSLT 1.0 processor: `tools/Schematron.java` runs the pipeline (the reference implementation, vendored unchanged in
  `spec/iso-schematron/` and used as data) on the JDK's own XSLTC, and `tools/schematron_check.py` runs the same stylesheets on libxslt through lxml. They are independent XSLT engines; they are not independent Schematron compilers,
  since both run one skeleton. A test requires them to print the same thing for every control document, every declared mutation of the harness, a sample of its generic mutants, and every defect of the Akoma Ntoso that the tests make.

## What is deliberately not modelled

Nothing here judges, scores or predicts a decision, and nothing depends on whether any body would accept the product. Whether an authority is good law, whether a cited source says what is claimed, whether an inquiry was reasonable,
is for a reader. The mode of a nonfrivolous argument is typed, but the document shows the author's own statement of the argument. The links between a legal and a factual contention, and the references that the preparer typed between contentions (the numbers that the text of one names), decide what a selection contains and assert nothing in a paper.

## Limits

* The presentation of a paper to a court (`Presentation`, `PresentingAct`) and the events of subdivision (c) (a motion for sanctions, service, withdrawal, correction, an order) are Java-only data: inert records with no table in the database and no part in any
  document, which nothing in the model performs or decides.
* One matter, one paper: the typing of the repository's existing certification. Typing decisions are listed in `tools/lift.py`; the links from a legal contention to the facts it relies on are either shared-source (mechanical) or proposed.
* The paper has no denials, so the denial tables are tested but not exercised by the real data, and `tools/db_check.py` does not yet compare them.
* A selection is another paper with the same contention ids; it can be written, but it cannot be stored beside the paper it was made from, because the store keys a contention by its id.
* The paragraph of a contention may name another by its number ("for the reasons in contention 1", "the warrants of contentions 1 to 5", "in contentions 4 and 6", and, in the source sentence of the fifth factual contention, "as in contention 4"). The model
  holds only the references that the preparer typed in `tools/lift.py`, nine in all (the second legal contention names the first, the sixth names the first five, the fifth factual contention names the fourth, the ninth names the fourth and the sixth), and the report
  of the lift lists each with the words that it comes from. Nothing reads the text of a contention for a number, so a number in free text that the preparer did not type is not a reference that the model or any check knows: a contention added to the data that names
  another by its number is not checked until someone types the reference, and a phrase that names no number ("the archive as above") is not one either. A number that names something that is not a contention of the paper ("finding 4", "position 6", "page 13") is not a reference.
* A selection keeps the numbers of its paper (the selection of the record opens (b)(2) at "5." and (b)(3) at "4."), and leaves out every contention that names one that the selection does not keep, and then every contention that names one of those, and so on
  (`UnsignedPaper.restrictedTo` says exactly what it keeps), so that no text of a selection sends a reader to a contention that is not there, as far as the references go that the preparer typed. A factual contention that was asked for can be left out the same way, and a
  selection can have none. This changed one of the two selections that `run.sh` writes: the selection of the restraint and its disclosure no longer has the sixth legal contention, which names the first five and the selection has four of them, so it has legal
  contentions 1 to 4 and factual contentions 1, 2, 3 and 11. Factual contention 11, which the sixth legal contention also relied on, is still there, and the fourth legal contention relies on it. The selection of the record keeps what it kept (legal contention 5 and
  factual contentions 4, 5 and 6): the fifth factual contention names the fourth, and the selection has both.
* The second regime (California Code of Civil Procedure section 128.7) is present only as a regime whose wording is not loaded: no primary text of it was read, so no document can be composed from it, and the compiler says so.
  Its values (twenty-one days, "primarily", five excluded categories) are not read from the statute, whose text is not in this repository, and no claim is made that they are right; the regime that both Rule 11 and section 128.7
  bind, which is there to show that several regimes may bind one paper, inherits that.
* libxml2's own Schematron (`xmllint --schematron`) cannot compile these rules (it has no `let`, and takes no predicate or axis in a context), so the two Schematron engines are the JDK's XSLT processor and libxslt, both running the one ISO skeleton.
* Several items of evidence are not held in this repository (session-archive snapshots, web pages); the record says so.
* The regenerated paper does not say everything that the original certification says as the original says it, and `tools/roundtrip.py` states exactly what it does not. It requires the text of every contention, its heading and number, the content words of its warrant and the links of
  its evidence to be the original's, and the title of the paper; and it compares the rest against a table, `spec/roundtrip-expected.tsv`, which lists each difference that is known: the wording of the evidence (the original says "Source: ...", and the paper says what the rule says, "Evidentiary
  support: ...", with the author's own words for the items and the address (if it is one that a reader can fetch: not a content address, which is the digest) and the digest of an item that the repository does not hold; the queries that derive the figures of three contentions are carried, as the author wrote them), the links inside the text of a contention (the text is carried, the link is not), the numbers of the paragraphs of (b)(1) and (b)(4), the headings of the sections (the
  paper has the rule's words), the category (which the original does not state), the full stop that ends the sentence of the proponent and of the date, and the parts and subsections that the typed document has and the original has not (the lead-in of (b) among them). A difference that is not in the table
  fails the run, and so does a row of the table that is no longer a difference.
