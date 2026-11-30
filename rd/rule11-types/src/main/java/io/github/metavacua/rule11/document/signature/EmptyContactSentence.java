package io.github.metavacua.rule11.document.signature;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The slot that the rule requires a signer to fill, shown empty because no signer has: {@code Address, e-mail address, and telephone number: —}. */
public record EmptyContactSentence() implements Sentence {

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clauses.label(RuleWords.ADDRESS_EMAIL_AND_TELEPHONE), Clause.of(Punctuation.SPACE_DASH)); }
}
