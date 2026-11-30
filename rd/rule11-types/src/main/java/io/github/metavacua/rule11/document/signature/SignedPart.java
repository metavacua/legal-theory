package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_UNREP;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.rule.Provision;

/** The signature part of a signed paper: a paragraph for each signer (at least one), and the paragraph that says it is signed, when, and over what content. */
@Provision({A_S1_SIGNED, A_S1_UNREP})
public record SignedPart(List<SignerParagraph> signers, SignedParagraph signed, Optional<VerificationParagraph> verification) implements SignaturePart {

  public SignedPart {
    Objects.requireNonNull(signers, "signers");
    signers = List.copyOf(signers);
    if (signers.isEmpty()) throw new IllegalArgumentException("a signed paper has at least one signer");
    Objects.requireNonNull(signed, "signed");
    Objects.requireNonNull(verification, "verification");
  }

  @Override public List<Node> children() {
    List<Node> l = new ArrayList<>(signers);
    l.add(signed);
    verification.ifPresent(l::add);
    return List.copyOf(l);
  }
}
