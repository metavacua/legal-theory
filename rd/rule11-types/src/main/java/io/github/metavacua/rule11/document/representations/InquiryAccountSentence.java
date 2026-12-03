package io.github.metavacua.rule11.document.representations;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.NotInRule;

/** The signer's own account of the inquiry that was made, as the signer wrote it, and a full stop unless it already ends a sentence. */
@NotInRule("The rule asks that the inquiry be reasonable under the circumstances and does not ask that it be described; the account is the signer's own, given where a reader "
    + "weighs the certification, and a paper may give none.")
public record InquiryAccountSentence(Content account) implements Sentence {

  public InquiryAccountSentence {
    Objects.requireNonNull(account, "account");
  }

  @Override public List<Clause> clauses() { return List.of(new Clause(Clauses.sentence(account))); }
}
