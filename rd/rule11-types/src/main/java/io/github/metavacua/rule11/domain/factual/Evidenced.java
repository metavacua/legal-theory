package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;

/** The contention has evidentiary support: at least one item of evidence. The signer may also identify further support that is anticipated. */
@Provision(B_3_SUPPORT)
public record Evidenced(List<EvidenceLink> evidence, List<Identification> furtherIdentified) implements FactSupport {

  public Evidenced {
    Objects.requireNonNull(evidence, "evidence");
    evidence = List.copyOf(evidence);
    if (evidence.isEmpty()) throw new IllegalArgumentException("a factual contention with evidentiary support has at least one item of evidence");
    Objects.requireNonNull(furtherIdentified, "furtherIdentified");
    furtherIdentified = List.copyOf(furtherIdentified);
  }

  public static Evidenced by(List<EvidenceLink> evidence) { return new Evidenced(evidence, List.of()); }
}
