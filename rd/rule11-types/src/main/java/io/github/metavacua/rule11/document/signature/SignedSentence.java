package io.github.metavacua.rule11.document.signature;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The paper is signed, on a date, over content with a digest: {@code Signed: 3 January 2000 (sha256:...).} The digest is a field of the model, not words of the rule. */
public record SignedSentence(Datum date, Datum digest) implements Sentence {

  public SignedSentence {
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(digest, "digest");
  }

  @Override public NonEmpty<Clause> clauses() {
    return NonEmpty.of(Clauses.label(RuleWords.SIGNED), Clauses.value(date, Punctuation.SPACE_OPEN, digest, Punctuation.CLOSE_STOP));
  }
}
