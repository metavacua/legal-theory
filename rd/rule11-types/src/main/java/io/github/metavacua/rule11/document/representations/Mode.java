package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_MODES;

import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.rule.Provision;

/** "A nonfrivolous argument for extending, modifying, or reversing existing law or for establishing new law": the four modes, each in the rule's words. */
@Provision(B_2_MODES)
public enum Mode {
  EXTENDING(RuleWords.EXTENDING), MODIFYING(RuleWords.MODIFYING), REVERSING(RuleWords.REVERSING), ESTABLISHING_NEW_LAW(RuleWords.ESTABLISHING_NEW_LAW);

  private final RuleWords words;

  Mode(RuleWords words) { this.words = words; }

  public RuleWords words() { return words; }
}
