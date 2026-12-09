package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/**
 * A row of the table {@code factual_contention} (Rule 11(b)(3)). Its topics are rows of {@code fact_topic}.
 *
 * @param seq the contention's number in the paper
 */
public record FactualContentionRow(String id, String paperId, int seq, String text) {

  public FactualContentionRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(text, "text");
  }
}
