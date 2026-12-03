package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_UNREP;

import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.rule.Provision;

/** The capacity in which a signer signs, in the rule's words: an attorney of record, or an unrepresented party. */
@Provision({A_S1_SIGNED, A_S1_UNREP})
public enum Capacity {
  ATTORNEY_OF_RECORD(RuleWords.ATTORNEY_OF_RECORD), UNREPRESENTED_PARTY(RuleWords.UNREPRESENTED_PARTY);

  private final RuleWords words;

  Capacity(RuleWords words) { this.words = words; }

  public RuleWords words() { return words; }
}
