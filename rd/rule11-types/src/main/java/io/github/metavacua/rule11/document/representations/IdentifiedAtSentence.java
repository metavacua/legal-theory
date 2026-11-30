package io.github.metavacua.rule11.document.representations;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** Where the identification is made: {@code Specifically so identified: position 6.} */
public record IdentifiedAtSentence(Datum source) implements Sentence {

  public IdentifiedAtSentence {
    Objects.requireNonNull(source, "source");
  }

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clauses.label(RuleWords.SPECIFICALLY_SO_IDENTIFIED), Clauses.value(source, Punctuation.STOP)); }
}
