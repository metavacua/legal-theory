package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_UNREP;

import java.util.Objects;

import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.rule.Provision;

/** A signed paper: its content, and the signature of at least one attorney of record or of an unrepresented party. */
@Provision({A_S1_SIGNED, A_S1_UNREP})
public record SignedPaper<R extends Regime>(PaperContent<R> content, Signature signature) implements Paper<R> {

  public SignedPaper {
    Objects.requireNonNull(content, "content");
    Objects.requireNonNull(signature, "signature");
  }
}
