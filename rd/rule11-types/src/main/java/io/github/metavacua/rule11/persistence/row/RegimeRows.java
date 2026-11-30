package io.github.metavacua.rule11.persistence.row;

import java.util.List;
import java.util.Objects;

/** The rows that say what a regime is: the regime, and the categories of paper it does not govern (Rule 11(d)). The scope triggers of the schema read them. */
public record RegimeRows(RegimeRow regime, List<RegimeExcludedCategoryRow> excluded) {

  public RegimeRows {
    Objects.requireNonNull(regime, "regime");
    Objects.requireNonNull(excluded, "excluded");
    excluded = List.copyOf(excluded);
  }
}
