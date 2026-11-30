package io.github.metavacua.rule11.document;

import java.util.Objects;

import io.github.metavacua.rule11.shared.NonEmpty;

/** A sentence that is entirely the author's: a contention, a purpose, a denial, a statement that there are no denials. It is exactly what the author wrote. */
public record StatementSentence(Content statement) implements Sentence {

  public StatementSentence {
    Objects.requireNonNull(statement, "statement");
  }

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clause.of(statement)); }
}
