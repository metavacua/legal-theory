package io.github.metavacua.rule11.document.paper;

import java.time.LocalDate;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The date of the paper: {@code 23 November 2026.} The sentence keeps the date as a date as well as the text that shows it, for formats that want one. */
public record DateSentence(Datum date, LocalDate value) implements Sentence {

  public DateSentence {
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(value, "value");
  }

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clause.of(date, Punctuation.STOP)); }
}
