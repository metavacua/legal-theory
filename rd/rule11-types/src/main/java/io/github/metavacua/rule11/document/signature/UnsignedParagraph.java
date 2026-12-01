package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S4_UNSIGNED;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** "Unsigned." and the empty slot for "the signer's address, e-mail address, and telephone number". */
@Provision(A_S4_UNSIGNED)
public record UnsignedParagraph(UnsignedSentence status, EmptyContactSentence contact) implements Paragraph {

  public UnsignedParagraph {
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(contact, "contact");
  }

  public UnsignedParagraph() { this(new UnsignedSentence(), new EmptyContactSentence()); }

  @Override public String id() { return StructureId.A_UNSIGNED.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(status, contact); }
}
