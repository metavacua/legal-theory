package io.github.metavacua.rule11.document.paper;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Origin;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.NotInRule;

/**
 * The date of the paper: {@code 23 November 2026.} The sentence holds the date, as a date, and where it comes from; the text that shows it is made from them, so that the text and
 * the date cannot disagree, and a format that wants the date as a date (a machine-readable date) has it.
 */
@NotInRule("The rule asks for no date of the paper; the date is the author's own, and a reader needs it to place the paper in time.")
public record DateSentence(LocalDate value, Origin origin) implements Sentence {

  public DateSentence {
    Objects.requireNonNull(value, "value");
    Objects.requireNonNull(origin, "origin");
  }

  /** The date as the paper shows it. */
  public Datum date() { return Datum.ofDate(value, origin); }

  @Override public List<Clause> clauses() { return List.of(Clause.of(date(), Punctuation.STOP)); }
}
