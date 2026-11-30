package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The contention has evidentiary support: at least one item of evidence. The signer may also identify further support that is anticipated. */
@Provision(B_3_SUPPORT)
public record Evidenced(NonEmpty<EvidenceLink> evidence, List<Identification> furtherIdentified) implements FactSupport {

  public Evidenced {
    Objects.requireNonNull(evidence, "evidence");
    furtherIdentified = List.copyOf(furtherIdentified);
  }

  public static Evidenced by(NonEmpty<EvidenceLink> evidence) { return new Evidenced(evidence, List.of()); }
}
