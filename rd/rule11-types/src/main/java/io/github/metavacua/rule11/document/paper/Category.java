package io.github.metavacua.rule11.document.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_PAPER;

import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.rule.Provision;

/** "Every pleading, written motion, and other paper": the three categories that Rule 11 governs, each in the rule's words. */
@Provision(A_S1_PAPER)
public enum Category {
  PLEADING(RuleWords.PLEADING), WRITTEN_MOTION(RuleWords.WRITTEN_MOTION), OTHER_PAPER(RuleWords.OTHER_PAPER);

  private final RuleWords words;

  Category(RuleWords words) { this.words = words; }

  public RuleWords words() { return words; }
}
