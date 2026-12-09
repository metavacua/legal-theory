package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code regime_excluded_category}: a category of paper that a regime does not govern (Rule 11(d)). */
public record RegimeExcludedCategoryRow(String regimeId, String category) {

  public RegimeExcludedCategoryRow {
    Objects.requireNonNull(regimeId, "regimeId");
    Objects.requireNonNull(category, "category");
  }
}
