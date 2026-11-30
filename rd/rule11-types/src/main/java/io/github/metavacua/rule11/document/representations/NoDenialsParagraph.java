package io.github.metavacua.rule11.document.representations;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.StatementSentence;

/** The signer's statement that the paper denies no factual contention, as written. */
public record NoDenialsParagraph(StatementSentence statement) implements Paragraph {

  public NoDenialsParagraph {
    Objects.requireNonNull(statement, "statement");
  }

  @Override public String id() { return "b_4_none"; }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(statement); }
}
