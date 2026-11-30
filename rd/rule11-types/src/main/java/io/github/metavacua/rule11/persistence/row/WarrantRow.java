package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code warrant}: "warranted by existing law or by a nonfrivolous argument" (Rule 11(b)(2)).
 *
 * @param id the database's own number, which gives the order of the warrants; on the way out it is the warrant's position in the paper, and the adapter
 *           replaces it by the number the database gives
 * @param kind {@code EXISTING_LAW} or {@code ARGUMENT}
 * @param mode the mode of an argument; empty for existing law
 * @param argument the signer's statement of an argument; empty for existing law
 */
public record WarrantRow(long id, String legalContentionId, String kind, Optional<String> mode, Optional<String> argument) {

  public WarrantRow {
    Objects.requireNonNull(legalContentionId, "legalContentionId");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(mode, "mode");
    Objects.requireNonNull(argument, "argument");
  }
}
