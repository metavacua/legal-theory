package io.github.metavacua.rule11.document.paper;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;

/**
 * What the paper is, in the rule's words, after the label that the rule's own sentence gives it ("The paper must state ..."): {@code The paper: other paper.} The
 * category alone ({@code Other paper.}) read as a phrase that stands for nothing.
 */
public record CategorySentence(Category category) implements Sentence {

  public CategorySentence {
    Objects.requireNonNull(category, "category");
  }

  @Override public List<Clause> clauses() { return List.of(Clauses.label(RuleWords.THE_PAPER), Clauses.value(RuleSpan.inline(category.words()), Punctuation.STOP)); }
}
