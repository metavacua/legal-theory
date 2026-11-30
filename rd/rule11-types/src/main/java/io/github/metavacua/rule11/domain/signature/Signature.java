package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_UNREP;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Sha256;

/**
 * The signature of a paper: at least one signer, the date, and the digest of the content that was signed. Signing is a human act. This type
 * records a signature that a person supplied; nothing in the model produces one.
 */
@Provision({A_S1_SIGNED, A_S1_UNREP})
public record Signature(List<Signer> signers, LocalDate date, Sha256 contentDigest) {

  public Signature {
    Objects.requireNonNull(signers, "signers");
    signers = List.copyOf(signers);
    if (signers.isEmpty()) throw new IllegalArgumentException("a signature has at least one signer (Rule 11(a))");
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(contentDigest, "contentDigest");
  }
}
