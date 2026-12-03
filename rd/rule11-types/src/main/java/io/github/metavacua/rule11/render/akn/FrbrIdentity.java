package io.github.metavacua.rule11.render.akn;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.shared.Checks;

/**
 * How an Akoma Ntoso document is identified, derived from the paper it was made from, by the OASIS Akoma Ntoso Naming Convention 1.0 (sections 4.5 to 4.8).
 * Three levels of the FRBR model identify it: the Work (the paper), the Expression (its text in a language, at a date) and the Manifestation (this XML).
 *
 * <p>The IRI of the Work is {@code /akn/us/doc/rule-11-certification/<author>/<date>/<number>}: the country (Rule 11 is a rule of the United States), the type of
 * the document (the element below {@code akomaNtoso}), its subtype (the {@code name} of the {@code doc}), the emanating actor (the author, an element of the
 * metadata), the date of the paper and its number (the id of the paper, so that a selection of a paper has an IRI of its own). The Expression adds the language and
 * the date of its version: {@code /eng@2026-11-23}. The Manifestation is the package, {@code .akn}. A component is introduced by {@code /!main}, and its
 * Manifestation ends in the extension of its format ({@code /!main.xml}).
 *
 * @param number         the id of the paper, which disambiguates the Work: {@code FRBRnumber}
 * @param workDate       the date of the paper: the Work's creation date
 * @param expressionDate the date of the version of the paper that this document has: the date of the paper (an unsigned paper)
 * @param author         the author's element of the metadata, if the options name one: the emanating actor, and the author of each level
 */
record FrbrIdentity(String number, LocalDate workDate, LocalDate expressionDate, Optional<MetaReference> author) {

  /** The country of the Work: Rule 11 is a rule of the United States. Also {@code FRBRcountry}. */
  static final String COUNTRY = "us";

  /** The type of the document: the element of Akoma Ntoso below {@code akomaNtoso}. */
  static final String DOCUMENT_TYPE = "doc";

  /** The subtype of the document: the {@code name} of the {@code doc}. */
  static final String SUBTYPE = "rule-11-certification";

  /** The language of the Expression, as ISO 639-2 alpha-3 has it. Also {@code FRBRlanguage}. */
  static final String LANGUAGE = "eng";

  /** The extension of the format of the Manifestation as a file, which is {@code FRBRformat}. */
  static final String FORMAT = "xml";

  FrbrIdentity {
    Checks.identifier(number, "the number of a Work");
    Objects.requireNonNull(workDate, "workDate");
    Objects.requireNonNull(expressionDate, "expressionDate");
    Objects.requireNonNull(author, "author");
  }

  /** The identification of the document of a paper. */
  static FrbrIdentity of(Document<? extends SignaturePart> document, Optional<MetaReference> author) {
    LocalDate date = document.identity().paragraph().date().value();
    return new FrbrIdentity(document.id(), date, date, author);
  }

  /** The IRI of the Work, {@code FRBRuri} of the {@code FRBRWork}. */
  String workUri() {
    return "/akn/" + COUNTRY + "/" + DOCUMENT_TYPE + "/" + SUBTYPE + author.map(a -> "/" + a.eId()).orElse("") + "/" + workDate + "/" + number;
  }

  /** The IRI of the main component of the Work, {@code FRBRthis} of the {@code FRBRWork}. */
  String workThis() { return workUri() + "/!main"; }

  /** The IRI of the Expression, {@code FRBRuri} of the {@code FRBRExpression}. */
  String expressionUri() { return workUri() + "/" + LANGUAGE + "@" + expressionDate; }

  /** The IRI of the main component of the Expression. */
  String expressionThis() { return expressionUri() + "/!main"; }

  /** The IRI of the Manifestation as a whole, the package: {@code FRBRuri} of the {@code FRBRManifestation}. */
  String manifestationUri() { return expressionUri() + ".akn"; }

  /** The IRI of the main component of the Manifestation, this file: {@code FRBRthis} of the {@code FRBRManifestation}. */
  String manifestationThis() { return expressionUri() + "/!main." + FORMAT; }
}
