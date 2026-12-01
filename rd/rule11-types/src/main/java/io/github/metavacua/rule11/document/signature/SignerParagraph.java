package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_UNREP;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/** One signer: who and in what capacity, and the contact details that the paper must state. */
@Provision({A_S1_SIGNED, A_S1_UNREP})
public record SignerParagraph(String id, SignerSentence signer, ContactSentence contact) implements Paragraph {

  public SignerParagraph {
    Checks.identifier(id, "a paragraph id");
    Objects.requireNonNull(signer, "signer");
    Objects.requireNonNull(contact, "contact");
  }

  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(signer, contact); }
}
