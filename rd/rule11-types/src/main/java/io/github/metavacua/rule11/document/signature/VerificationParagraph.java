package io.github.metavacua.rule11.document.signature;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;

/** The paragraph of the affidavit. A paper that need not be verified has none. */
public record VerificationParagraph(VerificationSentence verification) implements Paragraph {

  public VerificationParagraph {
    Objects.requireNonNull(verification, "verification");
  }

  @Override public String id() { return "a_verification"; }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(verification); }
}
