package io.github.metavacua.rule11.document.signature;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** A signer, and the capacity in which the signer signs: {@code A. Attorney, attorney of record.} */
public record SignerSentence(Datum name, Capacity capacity) implements Sentence {

  public SignerSentence {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(capacity, "capacity");
  }

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clause.of(name, Punctuation.COMMA_SPACE, RuleSpan.inline(capacity.words()), Punctuation.STOP)); }
}
