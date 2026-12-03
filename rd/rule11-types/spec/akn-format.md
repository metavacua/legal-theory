# The Akoma Ntoso format of a generated document

This is the contract between `AknRenderer` and every checker of its output: the OASIS schema, the Schematron rules of `rule11-akn.sch`, `tools/roundtrip.py`
and `tools/resolve_refs.py`. A checker needs nothing but the file. The format is Akoma Ntoso 3.0 (OASIS LegalDocML, namespace
`http://docs.oasis-open.org/legaldocml/ns/akn/3.0`); the renderer writes nothing that the schema does not allow, and `rule11-akn.sch` states what the
schema cannot.

## Shape

```
akomaNtoso (xmlns = the Akoma Ntoso namespace, declared here and nowhere else)
  doc[@name="rule-11-certification"]
    meta                     the metadata block: the identification derived from the paper, the rest carried (see below)
    preface                  the identity of the paper
      p > docTitle           the title
      p > docType            the category, in the rule's words ("The paper: other paper."; the label and the full stop that ends the sentence are text of the p)
      p > courtType          the court ("The court: " is text of the p, and so is the full stop)
      p > docProponent       who presents the paper; @refersTo is the element of the metadata that is the proponent, if the options name one
      p > docDate            when; @date is the typed date in ISO 8601 (2026-11-23), the text is the date as the paper writes it, without the full stop
      p                      the matter
    mainBody
      part                   (b) Representations to the Court: num "(b)", heading, then its five sections, in the rule's order; GUID b, eId part_b
        section              the lead-in of (b), "By presenting to the court ... formed after an inquiry reasonable under the circumstances:": no num and no heading, as the rule gives it none, one paragraph (and a second, the signer's account of the inquiry, if the paper has one); GUID b_lead; the first section in the document, and, since it has no num, counted after the numbered ones: eId part_b__sec_5
        section              (b)(1) the purpose; GUID b_1, eId part_b__sec_1
        section              (b)(2) the legal contentions; GUID b_2, eId part_b__sec_2
        section              (b)(3) the factual contentions: subsection b_3_supported and/or subsection b_3_identified, in that order; GUID b_3, eId part_b__sec_3
        section              (b)(4) the denials: nothing, or one paragraph b_4_none, or subsection b_4_warranted and/or subsection b_4_identified; GUID b_4, eId part_b__sec_4
    conclusions              where the vocabulary has "closing formulas, date and signature"
      blockContainer         (a) Signature: num "(a)", heading "Signature", then the paragraphs of the state the paper is in; GUID a, eId blockContainer_a
        blockContainer       one for each paragraph: the signers (class signer), then the signed paragraph; or the unsigned paragraph; and the verification, if any
          p                  one for each sentence; the state of the paper is a docStatus in it, and each signer a signature
```

Subdivision (a) is in the `conclusions` and not in the `mainBody` before (b), where the typed document and the XHTML have it: the vocabulary has the signature in the closing element,
and the `conclusions` follow the `mainBody` in the schema. It cannot be a `part`, which the `conclusions` cannot hold, so the part and its paragraphs are `blockContainer`s, the element
that the vocabulary has in the conclusions for "many individual block elements in a block context", and a `blockContainer` has a `num` and a `heading` as a part has. What is compared
between the Akoma Ntoso and the other formats is compared by the id of the node (`GUID`), and not by the place in the document.

## Nodes

Every node of the main body, that is, every part, section, subsection and paragraph, is the element of its level: `part`, `section`, `subsection`, `paragraph`. Every node of the
conclusions, the part and its paragraphs, is a `blockContainer`. Its `GUID` is the id of the node (see Identifiers, below) and its `eId` is made from its place.

A node holds, in this order: an optional `num`, an optional `heading`, then either other nodes (a part, a section, a subsection) or, for a paragraph, a `content` that holds its `p`
(in the conclusions, a paragraph holds its `p` itself).
A heading that begins with a numeral gives `num` (the numeral: `(b)(2)`, `1.`) and `heading` (the rest, without the space that separates them); a heading with
no numeral is only a `heading`; a node with no heading has neither.

A paragraph's `content` holds one `p` for each sentence of the paragraph, in order. The text of the `p` is the text of the sentence, exactly: no white space
is added at its start, at its end, or inside it. An element that holds text (`p`, `num`, `heading`, `docTitle`, `docType`, `courtType`, `docProponent`, `docDate`, `docStatus`, `signature`, `ref`) has no
white space but the text's own. A datum that links to its source (a piece of evidence, an authority, the place where an identification is made) is a
`ref[@href]` whose text is the datum's text; the href is the datum's link as the `LinkPolicy` of the renderer gives it. For the repository's certification
(`FileRelativeLinks`) it is relative to the directory of the file that holds it, so that it resolves from the file wherever the repository is: in `generated/`,
`../../../docs/court-record/matters/platform-tos-constitutional-limits/evidence/e.md`. An absolute URI such as `https://...` or `ni:///sha-256;...` is kept, as is a
path from the root of a server (the Akoma Ntoso ontology) and a fragment. The data names a file of the repository in one way, a path from the root of the repository
(`docs/court-record/matters/m/evidence/e.md`), in the database, in the `data-link` of the XHTML and so here, and the policy makes it relative to the file. A link is a `java.net.URI`
in the model, so a link that is not a URI (a space is `%20`) is not made. Any other datum is text.

A relative `href` in the metadata that is carried is a link too, and a policy rewrites it in the same way, with another base: the references of the metadata are relative to
the directory of the original certification that it was carried from, which is the matter's directory, and not to the root of the repository that the links of the data are from.
The reference to the matter is `README.md` in the original certification, and `../../../docs/court-record/matters/platform-tos-constitutional-limits/README.md` in a file in `generated/`.

## Identifiers

An element of the document has two identifiers, which do two different jobs.

* **`GUID` is the id of the node**: the application's own identifier, the one that the database, the XHTML (`data-id`) and the tests know the node by (`a`, `b_2`,
  `rule11b2_para_1`). The Naming Convention (5.3) has this attribute for exactly this: "an application-specific identifier ... meant as a way to place ids from legacy formats and collections", with no
  required syntax, and it does not decide conformance. It stays the same whatever the node's place is: a paragraph that is renumbered, or that a selection of the paper carries into another
  position, keeps its `GUID`, and `tools/roundtrip.py` pairs the paragraph of a regenerated file with the original's by it. The schema has a uniqueness constraint on `GUID` under `doc`, and
  the renderer refuses a document in which two nodes have one id.
* **`eId` is made from the element's place, by the Naming Convention (5.4)**: `[prefix "__"] element_ref ["_" number]`. The prefix is the full eId of the element that gives the context
  (the nearest `part`, `section`, `subsection`, `paragraph` or `blockContainer` above it; for an element in none, no prefix and no underscores). The `element_ref` is the element's name, and the short name that
  the convention gives it (5.4.2) where it has one: `sec` for a `section`, `subsec` for a `subsection`, `para` for a `paragraph` (a `blockContainer` has none). The number (5.4.3) is, for an element that has a `num`,
  the last label of it without its punctuation (`(b)(2)` in part b is `2`, `(a)` is `a`, `7.` is `7`: the labels before it are the numbers of the contexts, which the prefix already holds); for one that has none,
  its count among the elements of its name in its context that have none, from 1, skipping a count that an element of its name with a `num` has; for an element that is the only one of its name in its context (a
  `heading`, a `content`), none. So paragraph 2 of the subsection that holds the contentions that will likely have support, in (b)(3), is `part_b__sec_3__subsec_2__para_2`, its `heading` is
  `part_b__sec_3__subsec_2__para_2__heading` and the first `ref` in its `content` is `part_b__sec_3__subsec_2__para_2__ref_1`. In the conclusions, the second paragraph of subdivision (a) is
  `blockContainer_a__blockContainer_2`.

The Naming Convention makes the eId required (5.5.1) for the elements that use the schema's attribute group `idreq`; of the elements that this renderer writes, those are `part`, `section`,
`subsection`, `paragraph`, `blockContainer`, `heading`, `content` and `ref` (the others, such as `p`, `num` and `docTitle`, have an optional eId, and have none). Each of these has an `eId` in every document, which `AknEIdsTest` checks on
the documents of every kind of node and `rule11-akn.sch` on every document of `run.sh`. The `eId` of an element of `meta` is the one it was carried with, a label (5.4.2: for `TLCPerson` and its kind "a label of the person",
`mclean`), and is not built by the rule above; the renderer refuses a document in which two elements have one `eId`, in the metadata and outside it.

Where the convention leaves room: it leaves to the author of the manifestation whether the numbering of a `num` is global or local (5.4.3): here it is the numbering that the paper prints (the
contentions of each kind are numbered through the document, the factual contentions `1.` to `11.` in the repository's certification, and the number of a paragraph in its eId is that number, whichever subsection it is in); an implicit number is counted
locally, in the context of the element. The convention's `wId` (5.3, 5.5.2: the eId that an element had in the master expression) is not written: a document that has no `wId` is its own master expression
(5.5.2), and an application id such as `rule11b2_para_1` is not in the syntax that `wId` shares with `eId` (5.4), so it is not put there. No other part of section 5 of the convention is left unfollowed.

## What a paragraph is

The paragraphs whose id is not fixed by their kind name their kind in `class`. The others are known by their fixed id, which is their `GUID`. The paragraphs of `a` are
`blockContainer`s of the conclusions; the others are `paragraph`s of the main body.

| paragraph | `GUID` | `class` | `@refersTo` | sentences |
|---|---|---|---|---|
| unsigned (in `a`) | `a_unsigned` | none | none | `Unsigned.`; the empty slot `Address, e-mail address, and telephone number: —` |
| signer (in `a`, one for each signer, at least one) | the signer's paragraph id (`a_signer_1`, ...) | `signer` | none | the signer and the capacity (`A. Name, attorney of record.`); `Address, e-mail address, and telephone number: ...` |
| signed (in `a`) | `a_signed` | none | none | `Signed: 3 January 2000 (sha256:...).` |
| verification (in `a`, if any) | `a_verification` | none | none | `Affidavit: declarant: declaration` |
| purpose (in `b_1`) | `b_1_1` | none | none | the signer's purpose, as written |
| legal contention (in `b_2`) | the contention's id | `legal-contention` | `#new-law` if any warrant is an argument for establishing new law; else `#extension-of-law` if any warrant is an argument; else `#existing-law` | the contention; then `Warranted by: existing law (citation; citation).` and `Warranted by: <argument>` for each warrant, an `Existing law: citation; citation.` after an argument that builds on authorities |
| factual contention with support (in `b_3_supported`) | the contention's id | `factual-contention` | none | the contention; `Evidentiary support: item; item.` with a `ref` for each item; any `Specifically so identified: ...`, `Will likely have evidentiary support: ...`, `Further investigation or discovery: ...` the signer states |
| factual contention that will likely have support (in `b_3_identified`) | the contention's id | `likely-evidentiary-support` | none | the contention; the identifications the signer states and the contention's text does not already state; `Specifically so identified: <source>.` with a `ref` |
| statement of no denials (in `b_4`) | `b_4_none` | none | none | the statement, as written |
| denial warranted on the evidence (in `b_4_warranted`) | the denial's id | `warranted-denial` | none | the denial; `Warranted on the evidence: item; item.` with a `ref` for each item |
| denial on belief (in `b_4_identified`) | the denial's id | `belief-denial` | none | the denial; `Reasonably based on belief or a lack of information, specifically so identified: ...` |

The contention's text is the first `p` of its paragraph, and is exactly what the author wrote (a `Content` of the model: it never carries a link, so a
reference inside the author's own text is not carried into the file).

## What a sentence marks

A sentence is the text of a `p`, exactly. Where the vocabulary has an element for what a sentence is about, the element holds that and nothing else: not the label before it
(`The court:`), not the space, not the colon, and not the full stop that ends the sentence, which are text of the `p` before and after it. The renderer marks, by the kind of the sentence:

| sentence | element | holds | attributes |
|---|---|---|---|
| the category of the paper | `docType` | the category (`Pleading`) | |
| the court | `courtType` | the court's name | |
| who presents the paper | `docProponent` | the proponent as the author states it | `refersTo`: the element of the metadata that is the proponent |
| when | `docDate` | the date as the paper writes it | `date`: the typed date, `YYYY-MM-DD` |
| the paper is unsigned | `docStatus` | `Unsigned` | |
| the paper is signed (`Signed: ...`) | `docStatus` | `Signed` | |
| the date of the signature (`Signed: 3 January 2000 (sha256:...).`) | `date` | the date as the paper writes it, `3 January 2000` | `date`: the typed date, `YYYY-MM-DD` |
| a signer, and the capacity | `signature` | the signer and the capacity, `A. Fixture (a placeholder), attorney of record` | |

The state of the paper is in the markup, and not only in the text: a document has one `docStatus`, in subdivision (a), that says `Unsigned` or `Signed`; a signed paper has a paragraph
for each signer (class `signer`) with one `signature` in it, and an unsigned paper has no signer and no `signature`. `rule11-akn.sch` states this (`signature-states-state`,
`signed-has-signer`, `unsigned-has-no-signer`, `unsigned-has-no-signature`, `signed-has-a-date`, `unsigned-has-no-date`, `signer-signs`, `signature-is-of-a-signer`). A signed paper has one `date`,
that of the signature, whose `date` is the typed date that the signed sentence holds (as the sentence of the paper's own date holds its date); the contact lines and the digest are text.

## The metadata block

`meta` has two kinds of content. The **identification** is derived from the paper, by the OASIS Akoma Ntoso Naming Convention 1.0 (below). The rest of the
block, which belongs to the matter and not to the paper (the classification, the references: the keywords, the person who is the author, the role of an author, the
concepts that a warrant refers to, the reference to the matter), is carried as it was found in the repository's original certification, into every document the
renderer writes: the elements, their namespaces, their attributes (in the order that the JDK's DOM keeps them, which is alphabetical) and their text are carried;
the white space that only lays the original out between elements is not, and comments and processing instructions are not; a relative `href` is made relative to the file (see Nodes). The identification that the original has
identifies the original, a hand-made file, and is not carried. The rest of the document points into the references: `docProponent/@refersTo`, the `href` and `as` of
every `FRBRauthor`, and the `refersTo` of a legal contention (`#existing-law`, `#extension-of-law`, `#new-law`) name elements of `meta/references` by `eId`, and the
Schematron rule `refers-to-resolves` checks that the `refersTo` are there.

### The identification

The Naming Convention gives one IRI to each of the three FRBR levels (sections 4.5 to 4.8), and each IRI is a function of other elements of the metadata, which it
MUST correspond to. All of the following are derived from the paper (its id, its date) and from the author that the options of the renderer name; nothing here is carried.
The Schematron rules `work-iri` to `identification-author-is-the-proponent` (`spec/rule11-akn.sch`) check each against the other elements.

| level | `FRBRuri` | `FRBRthis` | other |
|---|---|---|---|
| Work | `/akn/us/doc/rule-11-certification/<author>/<date>/<number>` | the Work's `FRBRuri` and `/!main` | `FRBRcountry` `us`; `FRBRnumber` the paper's id; `FRBRdate` the date of the paper |
| Expression | the Work's `FRBRuri` and `/eng@<date>` | the Expression's `FRBRuri` and `/!main` | `FRBRlanguage` `eng`; `FRBRdate` the date of the version |
| Manifestation | the Expression's `FRBRuri` and `.akn` | the Expression's `FRBRuri` and `/!main.xml` | `FRBRformat` `xml`; `FRBRdate` that of the Expression |

* `/akn` and the country: the convention's prefix, then the country of the Work. Rule 11 is a rule of the United States, so `us`: the renderer writes documents
  of Rule 11 only, and the country is a constant of it (not read from the metadata that is carried).
* The type of the document is the element below `akomaNtoso`, which is `doc`; the subtype is the `name` of the `doc`, `rule-11-certification` (the convention
  says it MUST correspond to `FRBRsubtype` or, if there is none, to this `name`, and there is none).
* `<author>` is the emanating actor, which the convention says MUST correspond to the `FRBRauthor` of the Work: the `eId` of the person whom the options name as the
  proponent (`mclean` for `#mclean`). `<date>` is the date of the paper, as the Work's creation date (`FRBRdate`), `YYYY-MM-DD`. `<number>` is the id of the paper
  (`P1`), which the convention says MUST correspond to `FRBRnumber`: it is what makes a selection of a paper, which is another paper with an id of its own, a
  Work of its own (`P1-on-the-record`), with three IRIs of its own. Every character of a paper id (letters, digits, `.`, `_`, `-`) is allowed in an IRI as it is.
* The Expression is the paper in English at the date of its version. A paper is not an act, so its version is identified by its presentation date (4.6.1), and
  `FRBRdate` of the Expression is that date: the paper's date.
* The Manifestation is the package (`.akn`, 4.7), and its main component, the file, is `/!main.xml` (4.8.1): a component is introduced by `!`, and the format
  of the file ends the IRI, as `FRBRformat` says. The convention's Manifestation `FRBRdate` is the date of the markup: the paper's date again, for a file that is made
  from the paper and has no date of its own that the paper does not give.
* Each level has the proponent as its author, `as` the role `#author`, and the identification's `source` is the proponent.
* Left to the renderer where the convention leaves room: the subtype (the `name` of the `doc`) is placed in the IRI, and the actor, though the convention makes both
  optional; the version is the paper's date; a paper's number is its id and not `nn`; the format is `xml`, the value that the vocabulary's own examples give. If the options
  name no proponent, the IRI has no actor, the identification has no `source` and no `FRBRauthor`, and the schema refuses the document: it does not make an author up.

## What checks it

| check | where | what it decides |
|---|---|---|
| the OASIS schema `akomantoso30.xsd` | `AknXsdTest` (the JDK's validator), `tools/ValidateXsd.java` (the same validator, as `run.sh` runs it) and `xmllint --schema` (libxml2) | that the file is Akoma Ntoso 3.0 |
| the rules of Rule 11 | `spec/rule11-akn.sch`, run by `AknSchematronTest` and `HandMadePairTest` on the JDK's own XSLT processor (`tools/Schematron.java`), and by `run.sh` on that and on lxml's (`tools/schematron_check.py`): two XSLT engines running the one ISO skeleton in `spec/iso-schematron` (what is independent is the engine, not the Schematron compiler), which `SchematronEnginesTest` requires to agree; libxml2's own Schematron cannot compile it | what the schema cannot state: the eIds by the Naming Convention, the identification, the structure of (a) in the conclusions and (b) in the main body, the state of the paper in the markup, that a contention is warranted and a factual contention has its evidence, that ids and references are what they should be, that nothing is empty or padded |
| the words | `tools/akn_vs_xhtml.py`, run by `AknXhtmlCrossCheckTest` and by `run.sh` on every Akoma Ntoso file | that the file says what the XHTML of the same paper says: the same nodes (by `GUID` and `data-id`), nesting, element, kind, heading and numeral, sentences (each by its text) and links, the title and the identity, the state of the paper, the date of the `docDate`. The XHTML's words are the rule's, which its own oracles check against the rule's text; so a word of the rule that is another in the Akoma Ntoso is a difference |
| content preservation | `tools/roundtrip.py`, with `spec/roundtrip-expected.tsv` | that what the repository's original certification says of each contention is what the regenerated file says (the text, the heading and number, the content words of the warrant, the links of the evidence, and the title), and that every other difference is one that the table lists: a difference that is not in it, and a row of it that is not a difference, fail. What the regenerated file does not say as the original does, today, is in the table: the wording of the evidence, the queries, the links inside the text of a contention, the numbers of the paragraphs of (b)(1) and (b)(4), the headings of the sections, the category (which the original does not state), the full stop that ends the sentence of the proponent and of the date, and the structure that the original does not have |
| references | `tools/resolve_refs.py` | that every relative `ref/@href`, and the `href` of the `TLCReference` of the metadata that names the matter, names a file or a directory that exists, from the directory that the file is in (the `TLCPerson`, `TLCRole` and `TLCConcept` hrefs are paths of the Akoma Ntoso ontology, not files) |
