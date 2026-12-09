package io.github.metavacua.rule11.domain.denial;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_BELIEF;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_IDENTIFIED;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The denial is reasonably based on belief or a lack of information, and is specifically so identified: the identification says what the belief, or the
 * lack of information, is. Rule 11(b)(4) asks for nothing more of it (the further details of an identification belong to a factual contention, (b)(3)).
 */
@Provision({B_4_IDENTIFIED, B_4_BELIEF})
public record BeliefOrLackOfInformation(Statement identification) implements DenialBasis {

  public BeliefOrLackOfInformation {
    Objects.requireNonNull(identification, "identification");
  }
}
