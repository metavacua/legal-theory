package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_CONTENTIONS;

import java.util.Objects;
import java.util.Set;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;
import io.github.metavacua.rule11.shared.Statement;

/**
 * A factual contention and what supports it. Rule 11(b)(3): it has evidentiary support or, if specifically so identified, will likely have it.
 * A contention with neither cannot be built, because {@link FactSupport} has no third alternative.
 *
 * @param number its number in the paper, which other contentions' texts may refer to
 * @param topics the subjects that the author gives it, by which a selection of the paper is made (an essay on demand): zero or more, each a text that is not
 *               blank. The rule does not have them; this vocabulary belongs to the model
 */
@Provision(B_3_CONTENTIONS)
public record FactualContention(FactId id, int number, Statement text, FactSupport support, Set<String> topics) {

  public FactualContention {
    Objects.requireNonNull(id, "id");
    if (number < 1) throw new IllegalArgumentException("a contention is numbered from 1: " + number);
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(support, "support");
    Objects.requireNonNull(topics, "topics");
    topics = Set.copyOf(topics);
    topics.forEach(topic -> Checks.nonBlank(topic, "a topic"));
  }

  /** A factual contention that has no topic. */
  public FactualContention(FactId id, int number, Statement text, FactSupport support) {
    this(id, number, text, support, Set.of());
  }
}
