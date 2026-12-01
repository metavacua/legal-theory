package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code denial_evidence}: an item of evidence on which a denial is warranted (Rule 11(b)(4), "warranted on the evidence").
 *
 * @param derivation the derivation (such as a query) by which the item supports the denial, if there is one
 */
public record DenialEvidenceRow(String denialId, String evidenceId, Optional<String> derivation) {

  public DenialEvidenceRow {
    Objects.requireNonNull(denialId, "denialId");
    Objects.requireNonNull(evidenceId, "evidenceId");
    Objects.requireNonNull(derivation, "derivation");
  }
}
