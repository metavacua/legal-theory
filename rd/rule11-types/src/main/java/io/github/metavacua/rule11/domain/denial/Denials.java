package io.github.metavacua.rule11.domain.denial;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_DENIALS;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.NonEmpty;
import io.github.metavacua.rule11.shared.Statement;

/**
 * What a paper says under Rule 11(b)(4): it denies factual contentions, or it says that it denies none, or it says nothing about denials. A
 * paper that has denials has at least one.
 */
@Provision(B_4_DENIALS)
public sealed interface Denials permits Denials.None, Denials.NoneStated, Denials.Some {

  /** The paper says nothing about denials. */
  record None() implements Denials {
  }

  /** The paper states that it denies no factual contention. */
  record NoneStated(Statement statement) implements Denials {
    public NoneStated {
      Objects.requireNonNull(statement, "statement");
    }
  }

  /** The paper denies at least one factual contention. */
  record Some(NonEmpty<Denial> denials) implements Denials {
    public Some {
      Objects.requireNonNull(denials, "denials");
    }
  }
}
