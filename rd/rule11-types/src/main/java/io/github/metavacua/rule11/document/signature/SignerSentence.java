package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_UNREP;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** A signer, and the capacity in which the signer signs: {@code A. Attorney, attorney of record.} */
@Provision({A_S1_SIGNED, A_S1_UNREP})
public record SignerSentence(Datum name, Capacity capacity) implements Sentence {

  public SignerSentence {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(capacity, "capacity");
  }

  @Override public List<Clause> clauses() { return List.of(Clause.of(name, Punctuation.COMMA_SPACE, RuleSpan.inline(capacity.words()), Punctuation.STOP)); }
}
