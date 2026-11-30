package io.github.metavacua.rule11.document.paper;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The date of the paper, as a date: {@code 23 November 2026.} */
public record DateSentence(Datum date) implements Sentence {

  public DateSentence {
    Objects.requireNonNull(date, "date");
  }

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clause.of(date, Punctuation.STOP)); }
}
