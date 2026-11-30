package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/**
 * A row of the table {@code factual_contention} (Rule 11(b)(3)).
 *
 * @param seq the contention's number in the paper
 * @param topic not in the model: it labels the contention for selection ({@code PaperRepository.factsOnTopics}); empty if it has none
 */
public record FactualContentionRow(String id, String paperId, int seq, String topic, String text) {

  public FactualContentionRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(topic, "topic");
    Objects.requireNonNull(text, "text");
  }
}
