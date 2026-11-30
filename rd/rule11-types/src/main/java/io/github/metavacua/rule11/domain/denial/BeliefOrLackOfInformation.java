package io.github.metavacua.rule11.domain.denial;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_BELIEF;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_IDENTIFIED;

import java.util.Objects;

import io.github.metavacua.rule11.domain.factual.Identification;
import io.github.metavacua.rule11.rule.Provision;

/** The denial is reasonably based on belief or a lack of information, and is specifically so identified. */
@Provision({B_4_IDENTIFIED, B_4_BELIEF})
public record BeliefOrLackOfInformation(Identification identification) implements DenialBasis {

  public BeliefOrLackOfInformation {
    Objects.requireNonNull(identification, "identification");
  }
}
