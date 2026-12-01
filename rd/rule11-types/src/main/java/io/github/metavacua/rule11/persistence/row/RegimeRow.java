package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;
import java.util.OptionalInt;

/**
 * A row of the table {@code regime}: a regime is data in the store, and the adapter writes it from the regime that a paper names.
 *
 * @param safeHarborDays the days of the safe harbor, if the regime has one (a regime that does not implement {@code HasSafeHarbor} has none)
 */
public record RegimeRow(String id, String improperPurposeScope, OptionalInt safeHarborDays, String sourceStatus) {

  public RegimeRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(improperPurposeScope, "improperPurposeScope");
    Objects.requireNonNull(safeHarborDays, "safeHarborDays");
    Objects.requireNonNull(sourceStatus, "sourceStatus");
  }
}
