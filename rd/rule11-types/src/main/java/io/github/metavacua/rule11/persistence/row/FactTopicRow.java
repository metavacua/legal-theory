package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code fact_topic}: a topic that a factual contention carries, by which a selection of the paper is made. The model has it; the rule does not. */
public record FactTopicRow(String factId, String topic) {

  public FactTopicRow {
    Objects.requireNonNull(factId, "factId");
    Objects.requireNonNull(topic, "topic");
  }
}
