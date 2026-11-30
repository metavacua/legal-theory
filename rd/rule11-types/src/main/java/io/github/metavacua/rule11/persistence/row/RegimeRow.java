package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code regime}: a regime is data in the store, and the adapter writes it from the regime that a paper names. */
public record RegimeRow(String id, String improperPurposeScope, int safeHarborDays, String sourceStatus) {

  public RegimeRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(improperPurposeScope, "improperPurposeScope");
    Objects.requireNonNull(sourceStatus, "sourceStatus");
  }
}
