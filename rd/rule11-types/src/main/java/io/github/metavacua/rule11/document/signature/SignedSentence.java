package io.github.metavacua.rule11.document.signature;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.NotInRule;

/**
 * The paper is signed, on a date, over content with a digest: {@code Signed: 3 January 2000 (sha256:...).} The label is the rule's word; the date and the digest are not
 * words of the rule. The digest is the signature's own field, supplied by the person who signs: this record does not know the content, and a reader or a check can recompute
 * the digest from the paper (the Python check does, from the XHTML).
 */
@NotInRule("The rule asks that a paper be signed and does not ask for a date of signing or for a digest of what is signed; the digest is this project's way of "
    + "binding a signature to what it signs, and it lets the checks of a document recompute that binding from the file, and the date says when the signer "
    + "signed.")
public record SignedSentence(Datum date, Datum digest) implements Sentence {

  public SignedSentence {
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(digest, "digest");
  }

  @Override public List<Clause> clauses() {
    return List.of(Clauses.label(RuleWords.SIGNED), Clauses.value(date, Punctuation.SPACE_OPEN, digest, Punctuation.CLOSE_STOP));
  }
}
