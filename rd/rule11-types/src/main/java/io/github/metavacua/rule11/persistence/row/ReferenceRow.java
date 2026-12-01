package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/**
 * A row of the table {@code contention_reference}: the text of one contention of the paper names another by its number, as the preparer typed it. Both ends are the ids of
 * contentions of the paper, legal or factual, and an id names one thing in a paper, so the row does not say which kind each is: the contentions of the paper do. The model has
 * it; the rule does not.
 */
public record ReferenceRow(String paperId, String fromId, String toId) {

  public ReferenceRow {
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(fromId, "fromId");
    Objects.requireNonNull(toId, "toId");
  }
}
