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

/** What is identified: {@code Specifically so identified: ...}, as the signer states it. */
public record SpecificSentence(Content what) implements Sentence {

  public SpecificSentence {
    Objects.requireNonNull(what, "what");
  }

  @Override public List<Clause> clauses() {
    List<Span> value = new ArrayList<>(List.of(what));
    value.addAll(Clauses.stopUnlessEnded(what.text()));
    return List.of(Clauses.label(RuleWords.SPECIFICALLY_SO_IDENTIFIED), Clauses.value(value));
  }
}
