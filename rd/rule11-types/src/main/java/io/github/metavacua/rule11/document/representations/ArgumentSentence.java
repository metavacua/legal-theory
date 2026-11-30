package io.github.metavacua.rule11.document.representations;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.shared.NonEmpty;

/** "Warranted by a nonfrivolous argument": {@code Warranted by:} and the signer's statement of the argument, as written. */
public record ArgumentSentence(Content argument) implements Sentence {

  public ArgumentSentence {
    Objects.requireNonNull(argument, "argument");
  }

  @Override public NonEmpty<Clause> clauses() {
    List<Span> value = new ArrayList<>(List.of(argument));
    value.addAll(Clauses.stopUnlessEnded(argument.text()));
    return NonEmpty.of(Clauses.label(RuleWords.WARRANTED_BY), Clauses.value(value));
  }
}
