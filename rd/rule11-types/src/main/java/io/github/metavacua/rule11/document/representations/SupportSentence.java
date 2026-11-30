package io.github.metavacua.rule11.document.representations;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** "Have evidentiary support": {@code Evidentiary support: item; item.} */
public record SupportSentence(NonEmpty<Datum> evidence) implements Sentence {

  public SupportSentence {
    Objects.requireNonNull(evidence, "evidence");
  }

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clauses.label(RuleWords.EVIDENTIARY_SUPPORT), Clauses.value(Clauses.semicolonList(evidence))); }
}
