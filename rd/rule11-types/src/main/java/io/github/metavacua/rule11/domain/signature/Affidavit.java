package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S3;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;
import io.github.metavacua.rule11.shared.Statement;

/** An affidavit: who declares, and what is declared. */
@Provision(A_S3)
public record Affidavit(String declarant, Statement text) {

  public Affidavit {
    Checks.nonBlank(declarant, "declarant");
    Objects.requireNonNull(text, "text");
  }
}
