package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;

import io.github.metavacua.rule11.rule.Provision;

/** A range of rules, such as "Rules 26 through 37". */
@Provision(D_S1)
public record RuleRange(int from, int to) {

  public RuleRange {
    if (from < 1 || to < from) throw new IllegalArgumentException("a range of rules runs from a rule to a later or the same rule: " + from + ".." + to);
  }
}
