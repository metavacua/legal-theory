package io.github.metavacua.rule11.document.signature;

import java.util.List;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;

/** The paper is unsigned: {@code Unsigned.} ("an unsigned paper"). */
public record UnsignedSentence() implements Sentence {

  @Override public List<Clause> clauses() { return List.of(Clause.of(RuleSpan.capitalised(RuleWords.UNSIGNED), Punctuation.STOP)); }
}
