package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_BELIEF;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_IDENTIFIED;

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
import io.github.metavacua.rule11.rule.Provision;

/** "Are reasonably based on belief or a lack of information", "specifically so identified": the label is the rule's two phrases, and the value is the signer's identification. */
@Provision({B_4_IDENTIFIED, B_4_BELIEF})
public record BeliefSentence(Content what) implements Sentence {

  public BeliefSentence {
    Objects.requireNonNull(what, "what");
  }

  @Override public List<Clause> clauses() {
    Clause label = Clause.of(RuleSpan.capitalised(RuleWords.BELIEF_OR_LACK_OF_INFORMATION), Punctuation.COMMA_SPACE,
        RuleSpan.inline(RuleWords.SPECIFICALLY_SO_IDENTIFIED), Punctuation.COLON);
    List<Span> value = new ArrayList<>(List.of(what));
    value.addAll(Clauses.stopUnlessEnded(what.text()));
    return List.of(label, Clauses.value(value));
  }
}
