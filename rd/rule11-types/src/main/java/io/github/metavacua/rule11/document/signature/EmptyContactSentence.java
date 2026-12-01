package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S2;

import java.util.List;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** The slot that the rule requires a signer to fill, shown empty because no signer has: {@code Address, e-mail address, and telephone number: —}. */
@Provision(A_S2)
public record EmptyContactSentence() implements Sentence {

  @Override public List<Clause> clauses() { return List.of(Clauses.label(RuleWords.ADDRESS_EMAIL_AND_TELEPHONE), Clause.of(Punctuation.SPACE_DASH)); }
}
