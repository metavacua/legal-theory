# The XHTML format of a generated document

This is the contract between `XhtmlRenderer` and every checker of its output (the Schematron rules, the Python checks of what XPath 1.0 cannot say, the RELAX NG grammar
generated from the Java types, the database cross-check). A checker needs nothing but the file.

## Shape

```
html (xmlns = http://www.w3.org/1999/xhtml)
  head: meta[@charset], title (the paper's title), style
  body
    article[@data-type="Document"][@data-state="unsigned"|"signed"][@data-id=<paper id>]
      section*   one per top-level node of the document, in order: Identity, the signature part, the representations part
```

## Nodes

Every part, section, subsection and paragraph of the document is a `section`:

| attribute | value |
|---|---|
| `data-level` | `section`, `part`, `subsection` or `paragraph` (the level of the node; the document itself is the `article`) |
| `data-type` | the simple name of the Java record that is the node: `Identity`, `UnsignedPart`, `SignedPart`, `RepresentationsPart`, `LegalContentionParagraph`, ... |
| `data-id` | the identifier of the node, unique within the document (`identity`, `a`, `b_2`, a contention id, ...) |

A node holds, in this order: an optional heading (`h1` to `h5`), then either sentences (`p`; only a paragraph) or other nodes (`section`; never a paragraph).

The identity (`data-id="identity"`) has the title as its heading (the author's own text) and one paragraph (`IdentityParagraph`) of these sentences, in this order: what the paper is (`CategorySentence`: the label `The paper:` and the
category, both in the rule's words, as `The paper: other paper.`); the court, if the paper names one (`CourtSentence`: the label `The court:` and a datum; a paper that names none has no sentence about it, and nothing in its place); and, in
the author's own words, who presents the paper (`ProponentSentence`), when (`DateSentence`) and in what matter (`MatterSentence`, which is the author's whole paragraph, label included). Only the first two have words of the rule.

Subdivision (b) holds five sections, in the rule's order: the lead-in (`data-type="LeadInSection"`, `data-id="b_lead"`), and then (b)(1) to (b)(4) (`b_1` to `b_4`). The lead-in is what
the rule says before paragraph (1) ("By presenting to the court a pleading, written motion, or other paper--whether by signing, filing, submitting, or later advocating it--an attorney or
unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:"), and the rule gives it no number
and no caption, so the section has no heading. It holds one paragraph (`LeadInParagraph`, `b_lead_1`) that has one sentence (`LeadInSentence`) made of rule spans and punctuation only: five
rule spans, whose `data-provision` are `b.lead.presenting`, `b.lead.acts`, `b.lead.certifier`, `b.lead.standard` and `b.lead.inquiry`, in that order, and the text of the sentence is exactly the text
of the rule between the caption of (b) and paragraph (1). If the signer gives an account of the inquiry, a second paragraph (`InquiryAccountParagraph`, `b_lead_2`) has one sentence
(`InquiryAccountSentence`) that is one content span with the origin `<paper>/inquiry`: the account is the signer's own, and the rule does not ask for it.

Subdivision (b)(3) has two subsections, each only if the paper has a contention for it. A factual contention has evidentiary support or is specifically so identified, and not both (the
rule's two alternatives are exclusive). Under "Evidentiary support" a `SupportedParagraph` holds two sentences: the contention (`StatementSentence`) and the support (`SupportSentence`: the label
"Evidentiary support:" and the items of evidence). Under "Specifically so identified" an `IdentifiedParagraph` holds the contention's own sentence, which is what identifies it and is said once, and then,
each only if the signer states it and in this order: what else is identified (`SpecificSentence`), why support is likely (`LikelySentence`), the further investigation or discovery (`PlanSentence`),
and where the identification is made (`IdentifiedAtSentence`), which is a datum and a full stop and has no label: the place where an identification is made is not what is identified.

An item of evidence is one `datum` whose text is its description and then, in parentheses, in this order and each only if the item has it: its address (the item's source, if the repository does not hold a copy of it and the address is one
that a reader can fetch: a reader who has only the paper must be able to find it; a content address, `ni:///sha-256;...`, is not one, for it is the digest that the same parentheses give in full), `read on` and the day it was read, and `SHA-256` and its
64 hexadecimal digits, the whole of them. The datum links to the item's source as well, whatever the source is.

The means by which an item of evidence yields the figures that a contention states (a query) follows the sentence that names the support, one `DerivationSentence` for each item that has one and in the
order of the items, in a supported paragraph and in a paragraph of a denial warranted on the evidence. It is the author's own text, kept as written (the author's lead-in "Query:" or "Queries:", then
each query on a line of its own), in one content span whose origin is `<fact>/derivation/<evidence>` or `<denial>/derivation/<evidence>`, where `<evidence>` is an item that the paragraph cites as support. It has no
label of the rule's and no full stop. It is preformatted text: the XHTML style gives the sentence `white-space: pre-wrap`; the Markdown rendition writes it as code (between backticks if it is one line, and as a
fenced block if it has several, the fence being longer than any run of backticks in the text); the Akoma Ntoso writes a `block` named `sql`, as the original certification has it.

## Sentences, clauses, spans

* A sentence is a `p[@data-type=<simple name of the sentence record>]`. It contains clauses and nothing else.
* A clause is a `span[@data-level="clause"]`. It contains spans and nothing else.
* A span is a `span[@class=...]` that contains text and nothing else. There are five kinds, and no text exists outside a span:

| `class` | source of the text | other attributes |
|---|---|---|
| `rule` | the rule's own words, from the closed vocabulary `RuleWords` | `data-words` (the constant, e.g. `WARRANTED_BY`), `data-provision` (the outline id of the provision, e.g. `b.2.existing`) |
| `content` | text the author supplied, copied unchanged | `data-origin` (`owner/path`, e.g. `rule11b2_para_2/text`) |
| `datum` | a value formatted from a typed object (a date, a citation, an item of evidence, a name) | `data-origin`; `data-link` if it links to its source: a URI, which is a path from the root of the repository (every link of the data has that one base), a URL, or a content address |
| `numeral` | a subdivision label such as `(b)(2)` or an item number such as `7.` | none |
| `punctuation` | punctuation from a closed set | none |

* A heading (`h1`..`h5`) contains spans and nothing else.
* No white space is added inside `p`, headings, clauses or spans: the text of a sentence is the concatenation of its spans.
  White space exists only between block elements (`section`, `article`, `html`, `head`, `body`).

## Heading levels

`h1`: the title (in `Identity`); `h2`: a part; `h3`: a section; `h4`: a subsection, or a paragraph that is directly in a section; `h5`: a paragraph that is in a subsection.

## What a signature binds

The signed content is the text of `Identity` and of the representations part (subdivision (b)): for each node in document order, its heading text on a line, then each
of its sentences' text on a line, then its children's. Subdivision (a) is not included, since it holds the signature itself. The digest in the signed paragraph is the
SHA-256 of that text, encoded as UTF-8, shown as `sha256:` and 64 hexadecimal digits. A sentence whose text has line breaks of its own (the means of derivation) contributes them as they are.

## Origins

`owner` is the identifier of the paper (for the title, the court, the proponent, the date, the matter, the purpose, the account of the inquiry, the statement of no denials, the signers, the
signature and the affidavit) or of the contention, fact or denial that the text belongs to (for its text, its heading, its warrants, its support, its identifications).
`path` says which field. The forms in use are:

```
title  court  proponent  matter  date  purpose  inquiry  denials  affidavit/declarant  affidavit/text  signature/date  signature/digest
signer[i]/name  signer[i]/contact/address  signer[i]/contact/email  signer[i]/contact/telephone
<contention>/text  <contention>/heading  <contention>/warrant[i]/authorities/<authority>  <contention>/warrant[i]/argument  <contention>/warrant[i]/anchors/<authority>
<fact>/text  <fact>/support/<evidence>  <fact>/derivation/<evidence>  <fact>/identification/what  <fact>/identification/why  <fact>/identification/plan  <fact>/source
<denial>/denies  <denial>/support/<evidence>  <denial>/derivation/<evidence>  <denial>/identification/what
```
