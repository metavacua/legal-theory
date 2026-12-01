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
      p                      the category, in the rule's words ("Other paper.")
      p                      the court
      p > docProponent       who presents the paper; @refersTo is the element of the metadata that is the proponent, if the options name one
      p > docDate            when; @date is the typed date in ISO 8601 (2026-11-23), the text is the date as the paper writes it
      p                      the matter
    mainBody
      part[@eId="a"]         (a) Signature: num "(a)", heading "Signature", then the paragraphs of the state the paper is in
      part[@eId="b"]         (b) Representations to the Court: num "(b)", heading, then its four sections, in the rule's order
        section[@eId="b_1"]  (b)(1) the purpose
        section[@eId="b_2"]  (b)(2) the legal contentions
        section[@eId="b_3"]  (b)(3) the factual contentions: subsection b_3_supported and/or subsection b_3_identified, in that order
        section[@eId="b_4"]  (b)(4) the denials: nothing, or one paragraph b_4_none, or subsection b_4_warranted and/or subsection b_4_identified
```

## Nodes

Every part, section, subsection and paragraph of the document is the element of its level: `part`, `section`, `subsection`, `paragraph`. The `eId` is the id of
the node, which is unique within the document and distinct from every `eId` of the metadata (the renderer refuses a document that has two equal ids).

A node holds, in this order: an optional `num`, an optional `heading`, then either other nodes (a part, a section, a subsection) or a `content` (a paragraph).
A heading that begins with a numeral gives `num` (the numeral: `(b)(2)`, `1.`) and `heading` (the rest, without the space that separates them); a heading with
no numeral is only a `heading`; a node with no heading has neither.

A paragraph's `content` holds one `p` for each sentence of the paragraph, in order. The text of the `p` is the text of the sentence, exactly: no white space
is added at its start, at its end, or inside it. An element that holds text (`p`, `num`, `heading`, `docTitle`, `docProponent`, `docDate`, `ref`) has no
white space but the text's own. A datum that links to its source (a piece of evidence, an authority, the place where an identification is made) is a
`ref[@href]` whose text is the datum's text; the href is the datum's link as the `LinkPolicy` of the renderer gives it (for the repository's certification:
relative to the matter's directory, with the prefix `docs/court-record/matters/platform-tos-constitutional-limits/` removed; an absolute URI such as
`https://...` or `ni:///sha-256;...` unchanged). Any other datum is text.

## What a paragraph is

The paragraphs whose id is not fixed by their kind name their kind in `class`. The others are known by their fixed `eId`.

| paragraph | `eId` | `class` | `@refersTo` | sentences |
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

## The metadata block

`meta` has two kinds of content. The **identification** is derived from the paper, by the OASIS Akoma Ntoso Naming Convention 1.0 (below). The rest of the
block, which belongs to the matter and not to the paper (the classification, the references: the keywords, the person who is the author, the role of an author, the
concepts that a warrant refers to, the reference to the matter), is carried as it was found in the repository's original certification, into every document the
renderer writes: the elements, their namespaces, their attributes (in the order that the JDK's DOM keeps them, which is alphabetical) and their text are carried;
the white space that only lays the original out between elements is not, and comments and processing instructions are not. The identification that the original has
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
| the OASIS schema `akomantoso30.xsd` | `AknXsdTest` (the JDK's validator), `xmllint --schema` | that the file is Akoma Ntoso 3.0 |
| the rules of Rule 11 | `spec/rule11-akn.sch`, run by `AknSchematronTest` and `HandMadePairTest` on the JDK's own XSLT processor (`tools/Schematron.java`), and by `run.sh` on that and on lxml's (`tools/schematron_check.py`): two XSLT engines running the one ISO skeleton in `spec/iso-schematron` (what is independent is the engine, not the Schematron compiler), which `SchematronEnginesTest` requires to agree; libxml2's own Schematron cannot compile it | what the schema cannot state: the structure of (a) and (b), the state of the paper, that a contention is warranted and a factual contention has its evidence, that ids and references are what they should be, that nothing is empty or padded |
| content preservation | `tools/roundtrip.py` | that what the repository's certification says is what the regenerated file says, by content and not by layout |
| references | `tools/resolve_refs.py` | that every relative `ref/@href`, and the `href` of the `TLCReference` of the metadata that names the matter, names a file or a directory that exists (the `TLCPerson`, `TLCRole` and `TLCConcept` hrefs are paths of the Akoma Ntoso ontology, not files) |
