package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code supports_edge}: a link from a legal contention to a factual contention it relies on. The model has it; the rule does not. */
public record SupportsEdgeRow(String legalId, String factId, String basis) {

  public SupportsEdgeRow {
    Objects.requireNonNull(legalId, "legalId");
    Objects.requireNonNull(factId, "factId");
    Objects.requireNonNull(basis, "basis");
  }
}
