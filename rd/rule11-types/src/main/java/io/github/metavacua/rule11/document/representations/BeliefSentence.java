package io.github.metavacua.rule11.document.representations;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.shared.NonEmpty;

/** "Are reasonably based on belief or a lack of information", "specifically so identified": the label is the rule's two phrases, and the value is the signer's identification. */
public record BeliefSentence(Content what) implements Sentence {

  public BeliefSentence {
    Objects.requireNonNull(what, "what");
  }

  @Override public NonEmpty<Clause> clauses() {
    Clause label = Clause.of(RuleSpan.capitalised(RuleWords.BELIEF_OR_LACK_OF_INFORMATION), Punctuation.COMMA_SPACE,
        RuleSpan.inline(RuleWords.SPECIFICALLY_SO_IDENTIFIED), Punctuation.COLON);
    List<Span> value = new ArrayList<>(List.of(what));
    value.addAll(Clauses.stopUnlessEnded(what.text()));
    return NonEmpty.of(label, Clauses.value(value));
  }
}
