package io.github.metavacua.rule11.document.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_PAPER;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S2;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/**
 * What the paper is, in the rule's words, after the label that the rule's own sentence gives it ("The paper must state ..."): {@code The paper: other paper.} The
 * category alone ({@code Other paper.}) read as a phrase that stands for nothing.
 */
@Provision({A_S1_PAPER, A_S2})
public record CategorySentence(Category category) implements Sentence {

  public CategorySentence {
    Objects.requireNonNull(category, "category");
  }

  @Override public List<Clause> clauses() { return List.of(Clauses.label(RuleWords.THE_PAPER), Clauses.value(RuleSpan.inline(category.words()), Punctuation.STOP)); }
}
