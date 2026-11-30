package io.github.metavacua.rule11.document.signature;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The signer's address, e-mail address and telephone number, as the rule requires the paper to state them. */
public record ContactSentence(Datum address, Datum email, Datum telephone) implements Sentence {

  public ContactSentence {
    Objects.requireNonNull(address, "address");
    Objects.requireNonNull(email, "email");
    Objects.requireNonNull(telephone, "telephone");
  }

  @Override public NonEmpty<Clause> clauses() {
    return NonEmpty.of(Clauses.label(RuleWords.ADDRESS_EMAIL_AND_TELEPHONE),
        Clauses.value(address, Punctuation.SEMICOLON_SPACE, email, Punctuation.SEMICOLON_SPACE, telephone, Punctuation.STOP));
  }
}
