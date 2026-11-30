package io.github.metavacua.rule11.document.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The court to which the paper is presented: {@code The court: ...} ("By presenting to the court a pleading, written motion, or other paper"). */
public record CourtSentence(Datum court) implements Sentence {

  public CourtSentence {
    Objects.requireNonNull(court, "court");
  }

  @Override public NonEmpty<Clause> clauses() {
    List<Span> value = new ArrayList<>(List.of(court));
    value.addAll(Clauses.stopUnlessEnded(court.text()));
    return NonEmpty.of(Clauses.label(RuleWords.THE_COURT), Clauses.value(value));
  }
}
