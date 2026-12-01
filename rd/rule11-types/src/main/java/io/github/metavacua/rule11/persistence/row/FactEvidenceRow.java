package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code fact_evidence}: an item of evidence as one factual contention uses it. A contention that has such rows has evidentiary support
 * (Rule 11(b)(3)); one that has none is only identified.
 *
 * @param derivation the derivation (such as a query) by which the item supports the contention, if there is one
 */
public record FactEvidenceRow(String factId, String evidenceId, Optional<String> derivation) {

  public FactEvidenceRow {
    Objects.requireNonNull(factId, "factId");
    Objects.requireNonNull(evidenceId, "evidenceId");
    Objects.requireNonNull(derivation, "derivation");
  }
}
