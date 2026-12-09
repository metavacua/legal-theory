package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S4_UNSIGNED;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.rule.Provision;

/** The signature part of an unsigned paper: it says that the paper is unsigned, and the slot for the signer's contact details is present and empty. */
@Provision(A_S4_UNSIGNED)
public record UnsignedPart(UnsignedParagraph unsigned, Optional<VerificationParagraph> verification) implements SignaturePart {

  public UnsignedPart {
    Objects.requireNonNull(unsigned, "unsigned");
    Objects.requireNonNull(verification, "verification");
  }

  @Override public List<Node> children() {
    List<Node> l = new ArrayList<>(List.of(unsigned));
    verification.ifPresent(l::add);
    return List.copyOf(l);
  }
}
