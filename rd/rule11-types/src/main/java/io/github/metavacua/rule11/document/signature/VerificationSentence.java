package io.github.metavacua.rule11.document.signature;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The affidavit that verifies the paper or accompanies it: who declares, and what is declared. */
public record VerificationSentence(Datum declarant, Content declaration) implements Sentence {

  public VerificationSentence {
    Objects.requireNonNull(declarant, "declarant");
    Objects.requireNonNull(declaration, "declaration");
  }

  @Override public NonEmpty<Clause> clauses() {
    return NonEmpty.of(Clauses.label(RuleWords.AFFIDAVIT), Clauses.value(declarant, Punctuation.COLON_SPACE, declaration));
  }
}
