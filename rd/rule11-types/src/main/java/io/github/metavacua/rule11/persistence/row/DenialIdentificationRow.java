package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code denial_identification}: the specific identification of a denial that is reasonably based on belief or a lack of information (Rule 11(b)(4)). */
public record DenialIdentificationRow(String denialId, String what, String whyLikely, String plan) {

  public DenialIdentificationRow {
    Objects.requireNonNull(denialId, "denialId");
    Objects.requireNonNull(what, "what");
    Objects.requireNonNull(whyLikely, "whyLikely");
    Objects.requireNonNull(plan, "plan");
  }
}
