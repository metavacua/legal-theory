package io.github.metavacua.rule11.document;

import java.util.List;
import java.util.Objects;

/** A sentence that is entirely the author's: a contention, a purpose, a denial, a statement that there are no denials. It is exactly what the author wrote. */
public record StatementSentence(Content statement) implements Sentence {

  public StatementSentence {
    Objects.requireNonNull(statement, "statement");
  }

  @Override public List<Clause> clauses() { return List.of(Clause.of(statement)); }
}
