package io.github.metavacua.rule11.document.signature;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;

/** "Unsigned." and the empty slot for "the signer's address, e-mail address, and telephone number". */
public record UnsignedParagraph(UnsignedSentence status, EmptyContactSentence contact) implements Paragraph {

  public UnsignedParagraph {
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(contact, "contact");
  }

  public UnsignedParagraph() { this(new UnsignedSentence(), new EmptyContactSentence()); }

  @Override public String id() { return "a_unsigned"; }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(status, contact); }
}
