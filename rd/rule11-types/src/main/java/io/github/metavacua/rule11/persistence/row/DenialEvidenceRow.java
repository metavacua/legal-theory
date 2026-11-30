package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code denial_evidence}: an item of evidence on which a denial is warranted (Rule 11(b)(4), "warranted on the evidence"). */
public record DenialEvidenceRow(String denialId, String evidenceId, String derivation) {

  public DenialEvidenceRow {
    Objects.requireNonNull(denialId, "denialId");
    Objects.requireNonNull(evidenceId, "evidenceId");
    Objects.requireNonNull(derivation, "derivation");
  }
}
