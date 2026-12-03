package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S3;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;

/** The paper is verified, or accompanied by an affidavit. */
@Provision(A_S3)
public record Verified(Affidavit affidavit) implements Verification {

  public Verified {
    Objects.requireNonNull(affidavit, "affidavit");
  }
}
