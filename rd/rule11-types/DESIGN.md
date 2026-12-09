# Design

This project turns the text of Federal Rule of Civil Procedure 11 into Java types, stores the same structure in a relational database, and generates from it
the document that the rule specifies for a paper. This file says what the design is and why. It also says what an earlier version of this project got wrong,
because the corrections are the reasons for most of the decisions.

## What was wrong

The first slice modelled the document as a tree of strings: `Block(Level level, String production, ...)` and `Span(Src src, String text, String origin)`, checked at run time by
interpreting a table of regular expressions. That is the *tagged class* of Effective Java, item 23: one class with a tag field instead of a class hierarchy. It put the
structure of Rule 11 in a data file and left the type system with nothing to say. The rest of the code had the same disease: one 440-line class used as a namespace
for sixty types; static utility classes (`Document`, `AknWriter`, `Store`) with hundreds of lines; XML concatenated in a `StringBuilder`; JDBC written by hand with
`String` identifiers and sentinel texts; a phantom state parameter `Paper<R, S>` that the document builder threw away by testing `signature() != null`; `PASS` and `FAIL`
printed by a `main`; a shell script instead of a build; no unit tests.

The second version, which fixed that, repeated the mistake at a smaller scale. It wrote its own `NonEmpty<T>` collection (a head and a tail, with `of`, `from`, `map`, `stream`
and `iterator`) where Java says "at least one" with a `List` and `isEmpty()`; its own XML tree and writer where the JDK has DOM and `Transformer`; a third-party row-mapping
library (JDBI) where the JDK has JDBC; and a Schematron library that put a second XSLT engine on the test classpath. Each of those was a re-implementation of something the Java
platform already provides, and each has been removed.

## The rule for code

By default the code uses only the Java platform's own library. Custom code is the last resort: it is written only where the JDK has nothing, it is the smallest thing that
works, and it sits where it is needed. A third-party library is not the platform's library; the project has the ones listed here, each for something the JDK does not have.

| Need | What is used |
|---|---|
| Immutable data, alternatives, exhaustive checks | records, sealed interfaces, `switch` patterns without `default` (the language) |
| "At least one" | `java.util.List`, copied with `List.copyOf` and checked with `isEmpty()` in the record's compact constructor, so no instance without the element can exist |
| Absent values | `java.util.Optional` |
| Dates | `java.time` |
| Digest and hexadecimal text | `java.security.MessageDigest`, `java.util.HexFormat` |
| Relational storage | `java.sql` (JDBC) |
| XML, XHTML, Akoma Ntoso | `javax.xml` (DOM, `Transformer`, XSD validation) |
| Tests | JUnit (the JDK has no test framework); `javax.tools` for the compile-time tests and, with `com.sun.source`, for the three rules about the source |
| A database driver | `sqlite-jdbc`, loaded by `DriverManager` at run time (the JDK ships no database) |
| Layering test | `jdeps` (through `java.util.spi.ToolProvider`), which reads the dependencies of each class from its bytecode, and `java.lang.Class` for the shape of the types |

A type for "non-empty" was measured against what exists. The Checker Framework's Non-Empty Checker (4.4.0) runs on JDK 21 over all 163 files of the first version of this model in
about nine seconds, accepts `List.of(x)`, accepts a list after an `isEmpty()` test, and rejects `List.of()` and an unknown list at compile time. Bean Validation's `@NotEmpty`
(Hibernate Validator 9.2.0) declares the same constraint, but it validates after construction: a contention with no warrants was constructed without complaint and reported only
when a validator was asked. Neither is the platform's library, so neither is used, and the constructor check is what guarantees the invariant at run time.

## What the research found

Three agents researched, in parallel, how this is done properly (notes in the session scratchpad: `A-types.md`, `B-generics.md`, `C-persistence-xml.md`). They could
not read the Oracle tutorials, the JLS or the JEP texts (the proxy refused `docs.oracle.com` and `openjdk.org`); what they used instead is named, and every rule
below was **checked by compiling on JDK 21** rather than taken from a source.

* **Structure belongs in the types.** A grammar's sequence is a record; its choice is a sealed interface with one record per alternative; `+` is a `List<T>` that the compact
  constructor refuses to leave empty; `*` is a `List<T>` copied in the compact constructor; `?` is a named alternative or `Optional`. Operations over a closed hierarchy are exhaustive pattern-matching switches with no `default`:
  adding or deleting an alternative then breaks the build at every switch (verified, exact javac output kept in the notes). Sources read: the Amber design notes by Goetz and Bierman
  on records, sealed classes and exhaustiveness ("an exhaustive switch without a match-all clause is better than an exhaustive switch with one"); the JDK 21 Javadoc of `Record` and `Optional`.
* **JAXB and ANTLR are not models to copy.** `xjc` on the OASIS Akoma Ntoso schema fails without a binding file; with one it generates 172 mutable classes in which every hierarchical element is the same
  `Hierarchy` class holding `List<Object>`, and invalid trees build. ANTLR binds `?` to a nullable accessor and alternatives to non-sealed subclasses. Both let the type system say less than the grammar.
* **State belongs in the type of the value, not in a phantom type argument.** `Paper<R, S>` works for the one case tested (signing twice does not compile) but `S` is erased: both states are the
  same class at run time, equality cannot see it, a raw type forges it, overloads by state clash on erasure, and a record cannot hide its canonical constructor. When the states differ in what they hold, make
  them two records of a sealed interface. What the compiler can then enforce about the document is carried by a type argument: `Document<P extends SignaturePart>` is `Document<UnsignedPart>` for an
  unsigned paper and `Document<SignedPart>` for a signed one. javac 21 accepts exhaustive switches over such hierarchies and uses the type arguments in the exhaustiveness check; it has a known soundness
  hole for F-bounded generic sealed hierarchies (reproduced on 21.0.13.1), so no F-bounds are used here.
* **Regimes are generic and non-exclusive: bounded type parameters, and several regimes may bind one paper.** `Paper<R extends Regime>` keeps the regime's value. Each rule is an interface that extends
  `Regime` (`Rule11`, `Section1287`), and each thing that a regime can do is another (the capability `HasSafeHarbor`); a regime is a record that implements the interfaces that it is bound by, so `Frcp11` is a `Rule11` and has a
  safe harbor, and `Ccp1287` is a `Section1287` and has one. A paper that two rules bind has a regime that is both: `Frcp11AndCcp1287 implements Rule11, Section1287, HasSafeHarbor`, whose methods settle where the rules differ
  (the stricter improper-purpose test, the union of the excluded categories, the wording as well read as the less well read of the two, the longer safe harbor). A method demands exactly what it needs with a bound:
  `<R extends Rule11 & Section1287>` accepts a paper under `Frcp11AndCcp1287` and does not accept one under `Frcp11` (compile-time case 15); `compose` demands `Rule11` and nothing else, so it composes for the
  combined regime and not for `Ccp1287`; `SanctionsMotion` and `Service` demand `HasSafeHarbor`; and that a regime has its wording loaded does not imply that it has a safe harbor (`Rule11` does not extend `HasSafeHarbor`).
  An intersection bound is legal only on a type parameter or a cast, never as a type argument or a wildcard bound, and every bound after the first must be an interface (the record `Ccp1287` cannot be the second bound of
  `<R extends Rule11 & Ccp1287>`: javac says `intf.expected.here`), which is why each rule is an interface that a regime's record implements. Capabilities do not propagate through a combinator type such as `Both<A, B>`, so the regime that two rules bind is one type that implements them, and the bounds sit on the methods that need them and
  never on `Paper` itself. In the store a regime is data, a row of `regime` with the categories that it excludes: the combination is a row of its own, a paper names the one it is under by `regime_id`, the days of a safe harbor
  are NULL for a regime that has none, and `RegimeCatalogue.of(map)` lets a store name any regime.
* **Persistence.** JPA is a poor fit: the specification forbids records as entities, a sealed entity root fails at Hibernate bootstrap, and `@NotEmpty` fires on save and never on load. Plain JDBC, JDBI 3 and jOOQ
  were implemented side by side against one schema and gave identical results. The adapter is plain JDBC (`java.sql`): one prepared statement per table, one method per row record, explicit `setAutoCommit(false)`,
  `commit` and `rollback`. The JDK has no mapper from a `ResultSet` to a record (the column-to-component mapping is the content) and no unit of work beyond those three calls, so that, and the SQLite pragma that turns
  foreign keys on, is the adapter's whole custom code. An earlier version used JDBI; run over the 56 seeded-defect databases, that adapter and this one gave the same 729 lines of output. The SQL schema stays the source
  of truth (it has CHECK constraints, triggers and violation views); SQLite traps found: a CHECK that evaluates to NULL passes, foreign keys default to OFF, `:memory:` is per connection.
* **XML is the JDK's DOM, written by the JDK's `Transformer`.** String concatenation produced ill-formed XML in 6 of 7 hostile cases. The StAX writer is not enough, measured on JDK 21.0.13: it writes carriage return,
  line feed and tab raw, so a parser reads them back changed (CRLF becomes LF, and in an attribute they all become spaces), which would make the digest that a signature binds impossible to recompute from the file; and it
  writes U+0001, U+FFFE and lone surrogates without complaint. A DOM serialised by the identity `Transformer` writes carriage return as `&#13;` and the three in attributes as references, so text round-trips exactly, and
  it refuses U+0001 and a lone surrogate; it does not refuse U+FFFE and U+FFFF, which `Document.normalizeDocument()` with the `well-formed` parameter and an error handler does, for all four. `render.DomWriter` makes that
  check and writes. `INDENT` is never used: the JDK indents inline content too, putting each span of a sentence on its own line, which changes the text. The model keeps any text; an XML format refuses what XML cannot
  carry when it writes, with the DOM's own message.
* **Validation.** The JDK validates against the Akoma Ntoso XSD (`javax.xml.validation`), and libxml2 (`xmllint`) is the second implementation. The XSD does not require anything to be non-empty, so what it cannot say is said in
  Schematron (ISO/IEC 19757-3). The claim that the JDK has no Schematron was false: ISO Schematron is defined as a pipeline of XSLT 1.0 stylesheets (include, expand abstract patterns, compile to a stylesheet that writes SVRL, run
  that), and the JDK ships an XSLT 1.0 processor. `tools/Schematron.java` runs the reference stylesheets, vendored unchanged in `spec/iso-schematron/` and used as data, on the JDK's XSLTC with `javax.xml.transform` and nothing
  else, and `tools/schematron_check.py` runs the same stylesheets on libxslt through lxml. Two independent XSLT engines run one skeleton: what is independent is the engine, not the Schematron compiler. Comparing them was
  useful at once: the JDK's processor reads `ancestor::x[p][1]` as the farthest ancestor that satisfies `p`, where XPath 1.0 and libxslt read it as the nearest, so the two rules of `tools/rule11-xhtml.sch` that took the nearest node
  of a reverse axis are written `(ancestor::x[p])[last()]`, which both read alike. libxml2's own Schematron cannot compile these rules (it has no `let` and takes no predicate or axis in a context). The assertions about the XHTML
  of a paper are Schematron too (`tools/rule11-xhtml.sch`, on the same two engines), every one that XPath 1.0 can state, and what it cannot state (the rule's words against the rule's text, the digest, the forms that are regular expressions,
  the Markdown) is written in Python. An assertion cannot have a comment or an instruction for its context, which the ISO skeleton does not visit; the harness reports the assertions that no case made fail, which found the one that had
  been written so. The RELAX NG grammar is run by lxml and by `xmllint`, which are one implementation family in two builds (the libxml2 that lxml bundles, and the system's), and by jing,
  the reference implementation, which shares no code with libxml2 and is the independent one: it runs by default (`tools/jing_check.sh`, a pinned and checksummed download from Maven Central, which the build needs anyway), because it found a defect that
  both builds of libxml2 had accepted. The W3C Nu HTML Checker, a larger download that checks the XHTML5 and not the structure, is optional.
* **Testing "this must not compile".** `javax.tools.JavaCompiler` inside a JUnit test, asserting the javac diagnostic key and line, with a positive twin for each negative case; a shell loop that only checks that javac fails
  also passes on a typo.

## The design

### Layers and the dependency rule

```
shared  rule          value types (Statement, Sha256, ids) and the vocabulary of the rule (ProvisionId, @Provision)
domain.*              what Rule 11 talks about: regimes, signature, paper, legal and factual contentions, denials, events
document.*            the document that Rule 11 specifies, as types: parts, sections, subsections, paragraphs, sentences, clauses, spans
compose               the only place that turns domain objects into the document
render                Renderer port; Markdown, XHTML5, Akoma Ntoso; the XML formats build a DOM and one small class checks and writes it
persistence.row       the pure half of persistence: a record for each table, and the two mappers between rows and the model; it imports the model and no database
persistence.sqlite    the only package that imports java.sql; implements the PaperRepository port declared in the domain, with the rows of persistence.row
app                   wiring
```

Dependencies point inward. `domain` imports nothing but `shared` and `rule`; `document` does not know the domain; `compose` is the bridge; nothing in the model knows a renderer or an adapter.
A test reads the dependencies of every class from the bytecode, with the JDK's `jdeps`, and fails the build when a dependency points the wrong way.

### The model

* `Paper<R extends Regime>` is sealed: `UnsignedPaper<R>` and `SignedPaper<R>`. What differs between them is a `Signature`; what does not is `PaperContent<R>(regime, header, body)`, whose constructor holds the invariant that depends on the
  regime (Rule 11(d): a paper of a discovery category is outside the rule). Signing is a method of `UnsignedPaper`, so signing a signed paper does not compile. The system never produces a `Signature`: it records one that a person supplied.
* **Why `Signer` is two records and `ContentionKind` is an enum.** The three kinds of legal contention are one thing that the rule lists ("claims, defenses, and other legal contentions", all warranted in the same way), with one shape, so they are constants.
  The two signers have one shape today (a name and contact details), but they are two things that the rule describes in two phrases, each with its own condition: an attorney must be "of record" and signs "in the attorney's name", a party signs "personally" and only "if the
  party is unrepresented". Each is a type that carries its own phrase (`@Provision`), so that what the rule asks of one and not of the other has a place without a component that is empty for the other, and a switch over `Signer` is exhaustive without a default. What the
  document says of the capacity is its own enum, `Capacity`, which the composer maps from the type as it maps `ArgumentMode` to `Mode` and `PaperCategory` to `Category`: the document does not know the domain.
* The choices of Rule 11(b) are sealed interfaces with the rule's own two alternatives and no third: `Warrant = ExistingLaw | NonfrivolousArgument`; `FactSupport = Evidenced | Anticipated`; `DenialBasis = WarrantedOnEvidence |
  BeliefOrLackOfInformation`; and, of subdivision (a), `Verification = NotRequired | Verified` and `Signer = AttorneyOfRecord | UnrepresentedParty`. "At least one" is a list that the constructor will not leave empty: a legal contention with no warrant, a factual
  contention with an empty list of evidence, a signature with no signer cannot be built. The two alternatives of (b)(3) are exclusive ("have evidentiary support or, if specifically so identified, will likely have ..."): a contention that has support and
  anticipates more is simply `Evidenced`, and `Anticipated` is the paper's specific identification of the contention, whose details (`what`, `whyLikely`, `plan`, `source`) are each `Optional`, present only if the signer states them beyond the contention's own sentence, which
  already says what is identified. The schema refuses a contention that has both (a trigger on each table, and a view). `Denials = None | NoneStated | Some` has a state that is not the rule's: the paper's own statement that it denies none, which the real paper has.
* The body of a paper holds what Rule 11(b) is about, and what a reader needs in order to judge it: the purpose, the contentions and the denials, and the signer's own account of the inquiry (`Optional`: the certification is "formed after
  an inquiry reasonable under the circumstances", and no one is asked to say whether it was). The lead-in of (b) (who certifies, to what standard, after what inquiry) is not data of the paper but the rule's own words, which every document of a paper has as the first section of (b);
  there is no type for the standard or for the inquiry, since the rule's words are the standard and the signer's account is the one thing about the inquiry that the paper holds. `Presentation` and `PresentingAct` keep an act of presenting as inert data, like the events of (c). An identifier names one thing in a body, whether it is a legal contention, a factual contention or a denial, because the document has
  a node for each and a node has one id; the database says the same with triggers and a view. For the same reason it is not an id that the structure of the document gives one of its own
  nodes (`identity`, `a`, `b_2`, `b_4_none`, the paragraph of each signer `a_signer_1`, ...: `shared.StructureId`, the one list that the nodes of the document, the composer and the model name them from, and
  that a CHECK of each table of the database repeats, which a test compares with it), and neither a contention nor a denial has the id of the paper, which is the id of the document: a paper that broke this would be built, stored and loaded, and have no document.
  A paper id is not one of the structure's either. A factual contention may carry topics, by which a selection of the paper (an essay on demand) is made, and `Body.factsOnTopics` is a
  function of the model, so a copy of a paper selects what the paper did.
* The text of a contention may name another by its number ("for the reasons in contention 1"). That is data that the preparer types, and the body holds it as `references`, a set of `Reference(from, to)`, each end a `ContentionRef`, which is a `Legal(ContentionId)` or a
  `Factual(FactId)`: a number in a text names a legal contention or a factual one, and the type says which. The references belong to the body and not to either contention, because a reference from a legal contention to a factual one in the record of the
  legal contention would make `domain.legal` and `domain.factual` depend on each other. The body refuses a reference to a contention that the paper does not have, and a `Reference` refuses a contention that names itself. The model does not read the text of a contention for a
  number (no text is parsed to recover structure), so a number that nobody typed is not a reference. What the references decide is what a selection contains: `UnsignedPaper.restrictedTo` keeps the largest set of the contentions asked for, and of those that rely on them, that names
  nothing outside itself, so a selection does not send its reader to a contention that the paper in front of them lacks (a contention that was asked for can be left out, and a legal contention that is left with no kept factual contention to rely on goes too; a test compares the
  result with the largest such set found by trying every set). The database holds them in `contention_reference`, the ids of the two contentions (an id names one thing in a paper, so the contentions say their own kinds): a CHECK says that a contention does not name itself,
  triggers say that both ends are contentions of the paper that the row is for, and the view `v_dangling_reference` reports a row whose end has gone. `tools/db_check.py` reads the table, checks that no contention that a selection has names one that it has not, and derives
  the selection again from the rows when it is given the topics.
* `Header.court` is an `Optional<Court>`: presenting a paper to a court is an act that a paper may not have been through, and a paper may be for another body. A paper that names no court says nothing of one: the column is NULL, the
  document has no sentence about it, and no placeholder text stands for it. The identity block says what the paper is in the rule's own words after the rule's own label ("The paper: other paper."), the court if there is one
  ("The court: ..."), and, in the author's words, who presents the paper, when and in what matter; only the first two have words of the rule.
* Acts of a court, a movant or a signer are not behaviour of the model. Eleven phrases of the outline are classed `EXTERNAL_ACT`; a test fails if any Java element is derived from one. Their consequences appear only as inert records of events
  and as the content that a sanctions motion or an order must carry. A motion for sanctions names the unit that it challenges (`ChallengedUnit`) and holds the last day of "another time the court sets" if the court has set one, as data of
  the court's order; `periodEnd()` is the plain date arithmetic of the rule's first alternative (the service date and the regime's period, with no Rule 6) unless that day is given, and says nothing of what follows from it.

### The document

* One record per kind of part, section, subsection, paragraph and sentence of the document. `RepresentationsPart` is a record of `LeadInSection`, `PurposeSection`, `LegalContentionsSection`, `FactualContentionsSection` and `DenialsSection`, in that order, because the
  components are in that order. A `LegalContentionParagraph` has a contention sentence and a list of at least one `WarrantPart`. The signature part is `SignaturePart = UnsignedPart | SignedPart`, and the document's type argument says which.
* Every span of text has exactly one of five sources and there is no other text: `RuleSpan` (words of the rule, from the closed vocabulary `RuleWords`, each constant verified against the rule's text by a test), `Content` (the author's text, unchanged),
  `Datum` (a value formatted from a typed object), `Numeral` (a `Label`, the rule's own label of a subdivision such as `(b)(2)`, or an `Item`, the number of an item such as `7.`: the kind of a numeral is its type, and the number of an item is an `int`),
  `Punctuation` (a closed set). A document says what the rule says and what the record holds, and nothing about itself.
* The means by which an item of evidence yields the figures that a contention states (the query that the author wrote after "Query:") is an `EvidenceLink.derivation` in the model and a `fact_evidence.derivation` in the store, and a `DerivationSentence` in the document: the author's text, kept as written
  (the lead-in and each query on a line of its own), after the sentence that names the support. The rule does not ask for it and a reader who weighs the support needs it, so the type is declared `@NotInRule` with that reason. Each format writes it as what it is: code in the Markdown, preformatted text in the
  XHTML (`white-space: pre-wrap`), a `block` named `sql` in the Akoma Ntoso. Its origin names the item (`<fact>/derivation/<evidence>`), and an oracle requires that the item be one that the paragraph cites.
* The real paper is the author's, and the lift (`tools/lift.py`) types it without adding words. The description of each item of evidence is the author's own for it, as it stands in the author's `Source:` sentence ("findings 1 and 2", "consumer terms", "position 5": no gloss, nothing the contention
  already says; the date of the two web pages is the author's "with the addresses read on 2026-11-11"); the date and the digest that another file records for the PDF of the system card are that file's, and the paper does not print them as the certification's (the author's words, "with its SHA-256",
  send a reader to the essay that has them). The paper shows what an item has and compares no text with another to decide what to show. The lines "Existing law: ..." that follow an argument are the preparer's typing and not the author's: the author writes one `Warrant:` sentence for a contention and
  names no authority in it; the authorities are the ones that the text of the contention already cites, attached to the warrant that builds on them, and the report of the lift says so for each. The reviewers' second suggestion, to put those authorities inside the argument sentence, was not done: the typed
  model keeps an argument and the existing law that it builds on as two sentences. The author's one warrant sentence of legal contention 2 ("existing law, and a nonfrivolous argument for extending it to the concealed degradation of an automated service") is two warrants of the model, the rule's two
  alternatives, and so two sentences of the document; it cannot be one sentence without losing that split, and every word of it is kept.
* Every node and every sentence of a document is derived from the rule or says that it is not. The type names the phrases that ask for it (`@Provision`), or, if none does, says so and why (`@NotInRule(reason)`); a test fails on a type of the document that is a node or a sentence
  and has neither, and runs over a seeded bad type to show that it can fail. The exceptions are the proponent, the date and the matter of the paper (the author's own; so is the title, which is the heading of the identity), where an identification is made, the statement that a paper has no denials, the means of derivation of a figure,
  the signer's account of the inquiry, and the signing date and digest (the digest is this project's way of binding a signature to what it signs, which lets the checks recompute the binding from the file; the signature's own field is supplied by the person who signs and is not checked
  against the content in the domain, which does not know it). `mapping.md` lists each with its reason.
* `Node` is the read-only view that renderers use (`level`, `id`, `heading`, `children`, `sentences`, and `descendants()`, the node and all that it holds in document order); the structure is not in it, it is in the records that implement `Part`, `Section`, `Subsection` and `Paragraph`.
  A `Heading` is what the renderers need of a heading and no more: an optional `Numeral` and the words, with one space between them if it has both, so that no renderer finds a numeral by the text that it ends with or by the place of a span in a list.
* **The family of nodes is open, and that shows in one place.** `Node`, `Part`, `Section`, `Subsection`, `Paragraph` and `Sentence` are not sealed. A sealed interface needs the records that implement it in its own package, or in a named module with a `module-info`
  (javac 21: "class Node in unnamed module cannot extend a sealed class in a different package"), and the records that are nodes are in three packages (`document.paper`, `document.representations`, `document.signature`), one for each part of the paper that they are made from, and
  the interfaces that they implement are in a fourth (`document`). So the compiler cannot say that a switch over the nodes is exhaustive, and a renderer that has to tell nodes apart asks the type (`instanceof Identity`: the title of the paper is a section that is known by its type, and not by the id `identity`, which no node of another type may have)
  or the `Level`. The one `default` arm that this puts in the renderers is the one of `AknRenderer.kind`, which throws for a paragraph that it has no mapping for: every paragraph that a `Document` can hold is named above it, so no document reaches the arm today, and the paragraph that a future type adds is
  refused there and not written without the mark that its kind needs. Sealing the family would mean putting all the records that are nodes in one package or giving the project a `module-info`; neither was worth what it costs (the parts of the rule would no longer be packages, and the dependency checks, which read the bytecode by package, would change).
* **The XHTML format is keyed by the simple names of the Java types.** The `data-type` of a node or a sentence is the simple name of the record that it is, and the stylesheet selects on it. That is deliberate: the grammar of the format is generated from the types, so the names in the file are the names in the types, and
  to rename a type is to change the format, which the oracles notice (the grammar and the Schematron and the Python checks all say the old name) and a person has to accept by changing them in step.
  The stylesheet that each document carries has one selector that is not by type: the paragraphs of subdivision (a) are set close by the prefix `a_` of their ids (the ids that `StructureId` gives them), which a contention may have as well (`a_x` is not an id of the
  structure), so such a contention is set as closely as they are. A selector by the four paragraph types would be exact; it would change the `style` element of every document, and the one effect of the difference, the spacing of such a contention in a browser,
  was not worth that.

### Rendering and storage

* `Renderer` is the output port; each format is one small final class. The XML formats build an `org.w3c.dom.Document`, and `DomWriter` (JDK calls, and the laying out of the elements that hold only elements) checks its characters and serialises it with the JDK's `Transformer`; `DomWriter.element`
  is the one helper that makes an element in a namespace with its attributes.
* The Akoma Ntoso gives each element two identifiers that do two jobs: the id of the node as its `GUID` (the attribute that the OASIS Naming Convention has for an application's own identifier, which the database and the XHTML know the node by), and an `eId` that `EIds`
  makes from the element's place, by the convention's syntax (`part_b__sec_3__subsec_2__para_2`). The signature, subdivision (a), is in the `conclusions`, where the vocabulary has it, as `blockContainer`s, and the state of the paper is a `docStatus` and a signer a
  `signature`: the sentences of the identity and of the signature are marked by what they say (`docType`, `courtType`, `docProponent`, `docDate`), and the element holds the datum and not the label before it or the full stop after it. The metadata that belongs to the matter
  is carried; the identification (the IRIs of the Work, the Expression and the Manifestation) is derived from the paper (`FrbrIdentity`), so that each selection has its own. `AknMeta` is a value, a copy of the block that is not changed by anyone who holds an element.
* A link is a `java.net.URI` wherever the model has one (the source of an item of evidence, the url of an authority, the file where an identification is made, the link of a datum): the type is the check that a link is one (a space has to be written `%20`), and
  an empty URI, which names nothing but the document that holds it, is refused as well. The store holds a link as text, and the adapter reads it back with `URI.create`, refusing a text that is not one with a message that names the link. Every link of the data has one base,
  the root of the repository: in the database, in the `data-link` of the XHTML (so that the checks can compare the file with the database) and in the Markdown; a `LinkPolicy` decides what a file holds, `LinkPolicy.AS_GIVEN` for the XHTML, and `FileRelativeLinks` makes
  a link relative to the directory of the Akoma Ntoso file (`java.net.URI` for the syntax of a link, and `java.nio.file.Path.relativize` for the `..` that `URI.relativize` does not make), so that a reader's program resolves it from the file. The metadata that is
  carried from the original certification has references relative to the original's directory, which is not the base of the data, so it has a policy of its own with that base.
* A paper shows the address of an item of evidence that the repository does not hold only if it names something that a reader can fetch. A content address (`ni:///sha-256;...`, the link of the two archives of the real paper) is the digest that the same parentheses print in
  full, so it is not printed again; it stays the link of the datum.
* `PaperRepository` is declared in `domain.paper`; `SqlitePaperRepository` implements it in `persistence.sqlite`, with pure functions from rows to domain objects that call the domain constructors, so that every invariant is checked on the way in.
  A paper is saved whole and never overwritten, and the one change that a stored paper undergoes is the step from unsigned to signed: `recordSigning` records a signature that a person supplied (the state, the signers and the
  signature, in one transaction), as `UnsignedPaper.sign` makes it as a value. A value that may be absent is `Optional` in the model and NULL in the store, never an empty string or a sentinel text; a topic of a factual contention,
  the signer's account of the inquiry, and a regime's safe harbor are in the model and in the schema alike.

## How it is verified

1. **The compiler.** The structure is in the types; `-Xlint:all -Werror`; exhaustive switches without `default`.
2. **Unit tests and compile-time tests.** Every invariant; every "must not compile" claim, by key and line, each with a positive twin.
3. **Architecture tests.** The dependency rule; no cycles; only the persistence package, and within it only the SQLite adapter, touches `java.sql`; only the render packages touch the JDK's XML; the shape of the types, by reflection; and, read by javac's own parser, no `default` in a switch over a sealed type (but for the one over an open selector that is listed with its reason), no `null` in the model, and no copy of a collection (`List.copyOf`, `Set.copyOf`, `Map.copyOf`) that is not preceded by a null check of it by name, in any package. Each rule is run over deliberately bad sample classes and sources and must fail there.
4. **Mapping.** `mapping.md` enumerates, for each phrase of the rule, the interfaces, classes, records, enums and constants that are annotated with its id (`@Provision`); that is all that "carries" means here: the element says that it is made from the phrase, not that it models every word of it.
   A test checks that every modelled phrase has such an element and that no external act has one.
5. **Independent structure checks of the generated document**, not by the code that built it: a RELAX NG grammar generated from the Java types (a list is one-or-more where the record's constructor refuses an empty one; checked by lxml and `xmllint`, which are libxml2 in two builds, and by jing, which is not libxml2);
   assertions written by hand from the text of the rule (ISO Schematron for what XPath 1.0 can state, Python for the rest); each rule word verified against the rule's text; every origin of every span; the digest that a signature binds, recomputed from the XHTML; and a cross-check
   against the database. A harness makes defects in the controls: declared mutations, each of which must be rejected by the oracles that it names and for the reason it names; valid changes, which must be accepted; and generic mutants (every element deleted, swapped, renamed, given a stray attribute; every attribute deleted and changed; every text changed and emptied), each of which must be rejected by some oracle or be a change that no oracle that reads the structure could see.
6. **Standards validators.** XSD validation of the Akoma Ntoso output with two implementations (the JDK's, and libxml2's); Schematron on two XSLT engines; the RELAX NG grammar by jing as well; the W3C Nu HTML Checker for XHTML5, if asked for. The words of the Akoma Ntoso, which a schema cannot say, are
   checked by comparison with the XHTML of the same paper, node by node and sentence by sentence (`tools/akn_vs_xhtml.py`), since the XHTML's words are the ones that the oracles of the rule have checked; and what the Akoma Ntoso does not say as the original certification says it is a table
   (`spec/roundtrip-expected.tsv`) that a difference must be in, or the run fails.
7. **Database against Java.** Seeded defects applied to both; they must agree on what is forbidden.

## What is not modelled, and the limits

* Nothing judges, scores or predicts how any body would decide, and nothing depends on whether any body would accept a product. Whether an authority is good law, or a cited source says what is claimed, or an inquiry was reasonable, is for a reader.
* The mode of a nonfrivolous argument is typed (four modes), but the document shows the author's own statement of the argument, which names it.
* California section 128.7 is present only as a regime whose wording is not loaded: no primary text of it was read, so no document can be composed from it, and the compiler says so. Its values (twenty-one days,
  "primarily", five excluded categories) are not read from the statute, whose text is not in the repository, and no claim is made that they are right; the regime that both Rule 11 and section 128.7 bind inherits that caveat.
* The links between a legal and a factual contention (`SupportsLink`) and the references between contentions (`Reference`) decide what a selection contains and assert nothing in a document. The references are only the ones that the preparer typed: a number in the text
  of a contention that nobody typed is not checked.
