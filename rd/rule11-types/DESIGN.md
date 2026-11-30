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

## What the research found

Three agents researched, in parallel, how this is done properly (notes in the session scratchpad: `A-types.md`, `B-generics.md`, `C-persistence-xml.md`). They could
not read the Oracle tutorials, the JLS or the JEP texts (the proxy refused `docs.oracle.com` and `openjdk.org`); what they used instead is named, and every rule
below was **checked by compiling on JDK 21** rather than taken from a source.

* **Structure belongs in the types.** A grammar's sequence is a record; its choice is a sealed interface with one record per alternative; `+` is a `NonEmpty<T>` record; `*` is a
  `List<T>` copied in the compact constructor; `?` is a named alternative or `Optional`. Operations over a closed hierarchy are exhaustive pattern-matching switches with no `default`:
  adding or deleting an alternative then breaks the build at every switch (verified, exact javac output kept in the notes). Sources read: the Amber design notes by Goetz and Bierman
  on records, sealed classes and exhaustiveness ("an exhaustive switch without a match-all clause is better than an exhaustive switch with one"); the JDK 21 Javadoc of `Record` and `Optional`.
* **JAXB and ANTLR are not models to copy.** `xjc` on the OASIS Akoma Ntoso schema fails without a binding file; with one it generates 172 mutable classes in which every hierarchical element is the same
  `Hierarchy` class holding `List<Object>`, and invalid trees build. ANTLR binds `?` to a nullable accessor and alternatives to non-sealed subclasses. Both let the type system say less than the grammar.
* **State belongs in the type of the value, not in a phantom type argument.** `Paper<R, S>` works for the one case tested (signing twice does not compile) but `S` is erased: both states are the
  same class at run time, equality cannot see it, a raw type forges it, overloads by state clash on erasure, and a record cannot hide its canonical constructor. When the states differ in what they hold, make
  them two records of a sealed interface. What the compiler can then enforce about the document is carried by a type argument: `Document<P extends SignaturePart>` is `Document<UnsignedPart>` for an
  unsigned paper and `Document<SignedPart>` for a signed one. javac 21 accepts exhaustive switches over such hierarchies and uses the type arguments in the exhaustiveness check; it has a known soundness
  hole for F-bounded generic sealed hierarchies (reproduced on 21.0.13.1), so no F-bounds are used here.
* **Regimes are generic and non-exclusive, as capabilities.** `Paper<R extends Regime>` keeps the regime's value; what a regime can do is an interface (`HasSafeHarbor`, `Rule11 extends HasSafeHarbor`) and a method demands exactly
  what it needs with a bound such as `<R extends HasSafeHarbor>`. Intersection bounds are legal only on type parameters and casts, never as type arguments or wildcard bounds, and capabilities do not propagate through a
  combinator type, so the bounds sit on the methods that need them and never on `Paper` itself.
* **Persistence.** JPA is a poor fit: the specification forbids records as entities, a sealed entity root fails at Hibernate bootstrap, and `@NotEmpty` fires on save and never on load. Plain JDBC, JDBI 3 and jOOQ
  were implemented side by side against one schema and gave identical results; JDBI 3 is the smallest dependency (three jars, 1.2 MB) that maps rows to records without getting in the way. The SQL schema stays the source of truth
  (it has CHECK constraints, triggers and violation views); SQLite traps found: a CHECK that evaluates to NULL passes, foreign keys default to OFF, `:memory:` is per connection.
* **XML is written with a library.** String concatenation produced ill-formed XML in 6 of 7 hostile cases. The JDK's StAX writer escapes and declares namespaces correctly, but it writes characters that XML 1.0 forbids
  (U+0001, lone surrogates), so the model's text types refuse them when they are made (`Statement`, `Datum`, `XmlText`). Mixed content must never be pretty-printed: white space inside a paragraph is part of its text.
* **Validation.** The JDK validates against the Akoma Ntoso XSD, but the XSD does not require anything to be non-empty, so what it cannot say is said in Schematron (ISO/IEC 19757-3), run in Java with ph-schematron and in
  Python with lxml. The W3C Nu HTML Checker runs here and checks the XHTML5.
* **Testing "this must not compile".** `javax.tools.JavaCompiler` inside a JUnit test, asserting the javac diagnostic key and line, with a positive twin for each negative case; a shell loop that only checks that javac fails
  also passes on a typo.

## The design

### Layers and the dependency rule

```
shared  rule          value types (NonEmpty, Statement, Sha256, ids) and the vocabulary of the rule (ProvisionId, @Provision)
domain.*              what Rule 11 talks about: regimes, signature, paper, legal and factual contentions, denials, events
document.*            the document that Rule 11 specifies, as types: parts, sections, subsections, paragraphs, sentences, clauses, spans
compose               the only place that turns domain objects into the document
render                Renderer port; Markdown, XHTML5, Akoma Ntoso; a small typed XML tree and one StAX writer
persistence.sqlite    the only package that imports java.sql and JDBI; implements the PaperRepository port declared in the domain
app                   wiring
```

Dependencies point inward. `domain` imports nothing but `shared` and `rule`; `document` does not know the domain; `compose` is the bridge; nothing in the model knows a renderer or an adapter.
An ArchUnit test fails the build when a dependency points the wrong way.

### The model

* `Paper<R extends Regime>` is sealed: `UnsignedPaper<R>` and `SignedPaper<R>`. What differs between them is a `Signature`; what does not is `Content<R>(regime, header, body)`, whose constructor holds the invariant that depends on the
  regime (Rule 11(d): a paper of a discovery category is outside the rule). Signing is a method of `UnsignedPaper`, so signing a signed paper does not compile. The system never produces a `Signature`: it records one that a person supplied.
* The choices of Rule 11(b) are sealed interfaces with the rule's own two alternatives and no third: `Warrant = ExistingLaw | NonfrivolousArgument`; `FactSupport = Evidenced | Anticipated`; `DenialBasis = WarrantedOnEvidence |
  BeliefOrLackOfInformation`; `Denials = None | NoneStated | Some`; `Verification = NotRequired | Verified`; `Signer = AttorneyOfRecord | UnrepresentedParty`. "At least one" is `NonEmpty`: a legal contention with no warrant, a factual contention with neither
  evidence nor identification, a signature with no signer cannot be built.
* Acts of a court, a movant or a signer are not behaviour of the model. Eleven phrases of the outline are classed `EXTERNAL_ACT`; a test fails if any Java element is derived from one. Their consequences appear only as inert records of events
  and as the content that a sanctions motion or an order must carry.

### The document

* One record per kind of part, section, subsection, paragraph and sentence of the document. `RepresentationsPart` is a record of `PurposeSection`, `LegalContentionsSection`, `FactualContentionsSection` and `DenialsSection`, in that order, because the
  components are in that order. A `LegalContentionParagraph` has a contention sentence and a `NonEmpty<WarrantPart>`. The signature part is `SignaturePart = UnsignedPart | SignedPart`, and the document's type argument says which.
* Every span of text has exactly one of five sources and there is no other text: `RuleSpan` (words of the rule, from the closed vocabulary `RuleWords`, each constant verified against the rule's text by a test), `Content` (the author's text, unchanged),
  `Datum` (a value formatted from a typed object), `Numeral`, `Punctuation` (a closed set). A document says what the rule says and what the record holds, and nothing about itself.
* `Node` is the read-only view that renderers use (`level`, `id`, `heading`, `children`, `sentences`); the structure is not in it, it is in the records that implement `Part`, `Section`, `Subsection` and `Paragraph`.

### Rendering and storage

* `Renderer` is the output port; each format is one small final class. XML formats build `XmlElement` trees (closed `Tag` enums per vocabulary) and write them with one StAX `XmlWriter`.
* `PaperRepository` is declared in `domain.paper`; `SqlitePaperRepository` implements it in `persistence.sqlite`, with pure functions from rows to domain objects that call the domain constructors, so that every invariant is checked on the way in.

## How it is verified

1. **The compiler.** The structure is in the types; `-Xlint:all -Werror`; exhaustive switches without `default`.
2. **Unit tests and compile-time tests.** Every invariant; every "must not compile" claim, by key and line, each with a positive twin.
3. **Architecture tests.** The dependency rule; no cycles; only the persistence package touches `java.sql`.
4. **Mapping.** `mapping.md` enumerates, for each phrase of the rule, the interfaces, classes, records, enums and constants that carry it; a test checks that every modelled phrase is carried and no external act is.
5. **Independent structure checks of the generated document**, not by the code that built it: a RELAX NG grammar generated from the Java types (checked by libxml2 and by lxml); assertions written by hand from the text of the rule (ISO Schematron and Python);
   each rule word verified against the rule's text; every origin of every span; the digest that a signature binds, recomputed from the XHTML; and a cross-check against the database. A harness applies more than thirty seeded structural mutations
   and requires each to be rejected by the oracles that should see it.
6. **Standards validators.** XSD validation of the Akoma Ntoso output with two implementations; Schematron; the W3C Nu HTML Checker for XHTML5.
7. **Database against Java.** Seeded defects applied to both; they must agree on what is forbidden.

## What is not modelled, and the limits

* Nothing judges, scores or predicts how any body would decide, and nothing depends on whether any body would accept a product. Whether an authority is good law, or a cited source says what is claimed, or an inquiry was reasonable, is for a reader.
* The mode of a nonfrivolous argument is typed (four modes), but the document shows the author's own statement of the argument, which names it.
* California section 128.7 is present only as a regime whose wording is not loaded: no primary text of it was read, so no document can be composed from it, and the compiler says so.
* The links between a legal and a factual contention (`SupportsLink`) decide what a selection contains and assert nothing in a document.
