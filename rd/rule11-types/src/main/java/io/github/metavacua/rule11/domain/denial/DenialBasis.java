package io.github.metavacua.rule11.domain.denial;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_BELIEF;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_IDENTIFIED;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_WARRANTED;

import io.github.metavacua.rule11.rule.Provision;

/** A denial is warranted on the evidence or, if specifically so identified, reasonably based on belief or a lack of information: exactly these two. */
@Provision({B_4_WARRANTED, B_4_IDENTIFIED, B_4_BELIEF})
public sealed interface DenialBasis permits WarrantedOnEvidence, BeliefOrLackOfInformation {
}
