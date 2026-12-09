package io.github.metavacua.rule11.document.representations;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.NotInRule;

/**
 * The place where the identification is made: the linked datum that names it, and a full stop, as {@code Position 6.} It has no label. The label that an earlier version
 * gave it ("Specifically so identified: position 6.") said that position 6 is what is identified, and it is the place where it is made; the author's own word for
 * that is "Source", which is not a word of the rule.
 */
@NotInRule("The rule asks that a factual contention be specifically so identified and does not ask where the identification is made; the place is the author's own "
    + "statement, and a reader needs it to find what is identified.")
public record IdentifiedAtSentence(Datum source) implements Sentence {

  public IdentifiedAtSentence {
    Objects.requireNonNull(source, "source");
  }

  @Override public List<Clause> clauses() { return List.of(Clause.of(source, Punctuation.STOP)); }
}
