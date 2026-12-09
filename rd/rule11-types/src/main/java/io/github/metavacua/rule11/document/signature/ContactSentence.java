package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S2;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** The signer's address, e-mail address and telephone number, as the rule requires the paper to state them. */
@Provision(A_S2)
public record ContactSentence(Datum address, Datum email, Datum telephone) implements Sentence {

  public ContactSentence {
    Objects.requireNonNull(address, "address");
    Objects.requireNonNull(email, "email");
    Objects.requireNonNull(telephone, "telephone");
  }

  @Override public List<Clause> clauses() {
    return List.of(Clauses.label(RuleWords.ADDRESS_EMAIL_AND_TELEPHONE),
        Clauses.value(address, Punctuation.SEMICOLON_SPACE, email, Punctuation.SEMICOLON_SPACE, telephone, Punctuation.STOP));
  }
}
