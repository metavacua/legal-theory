package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;

import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/** An item of evidence as one contention uses it, with the derivation (such as a query) by which it supports the contention, if there is one. */
@Provision(B_3_SUPPORT)
public record EvidenceLink(EvidenceItem item, Optional<Statement> derivation) {

  public EvidenceLink {
    Objects.requireNonNull(item, "item");
    Objects.requireNonNull(derivation, "derivation");
  }

  public static EvidenceLink of(EvidenceItem item) { return new EvidenceLink(item, Optional.empty()); }
}
