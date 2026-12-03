package io.github.metavacua.rule11.domain.denial;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_DENIALS;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/** A denial of a factual contention, and its basis. Rule 11(b)(4): the denials "are warranted on the evidence or, if specifically so identified, are reasonably based on belief or a lack of information". */
@Provision(B_4_DENIALS)
public record Denial(DenialId id, Statement denies, DenialBasis basis) {

  public Denial {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(denies, "denies");
    Objects.requireNonNull(basis, "basis");
  }
}
