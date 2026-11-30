package io.github.metavacua.rule11.domain.denial;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_WARRANTED;

import java.util.Objects;

import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The denial is warranted on the evidence: at least one item of evidence. */
@Provision(B_4_WARRANTED)
public record WarrantedOnEvidence(NonEmpty<EvidenceLink> evidence) implements DenialBasis {

  public WarrantedOnEvidence {
    Objects.requireNonNull(evidence, "evidence");
  }
}
