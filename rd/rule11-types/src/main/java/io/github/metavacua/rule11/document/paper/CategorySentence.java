package io.github.metavacua.rule11.document.paper;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.Sentence;

/** The category of the paper, in the rule's words: {@code Other paper.} */
public record CategorySentence(Category category) implements Sentence {

  public CategorySentence {
    Objects.requireNonNull(category, "category");
  }

  @Override public List<Clause> clauses() { return List.of(Clause.of(RuleSpan.capitalised(category.words()), Punctuation.STOP)); }
}
