package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_CONTENTIONS;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * A factual contention and what supports it. Rule 11(b)(3): it has evidentiary support or, if specifically so identified, will likely have it.
 * A contention with neither cannot be built, because {@link FactSupport} has no third alternative.
 */
@Provision(B_3_CONTENTIONS)
public record FactualContention(FactId id, int number, Statement text, FactSupport support) {

  public FactualContention {
    Objects.requireNonNull(id, "id");
    if (number < 1) throw new IllegalArgumentException("a contention is numbered from 1: " + number);
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(support, "support");
  }
}
