package io.github.metavacua.rule11.domain.factual;

import java.util.Objects;

import io.github.metavacua.rule11.shared.Statement;

/** A detail of an identification that the signer either states or does not: the model says which, instead of using a placeholder text. */
public sealed interface Detail permits Detail.Stated, Detail.NotStated {

  /** The signer states the detail. */
  record Stated(Statement text) implements Detail {
    public Stated {
      Objects.requireNonNull(text, "text");
    }
  }

  /** The signer does not state the detail. */
  record NotStated() implements Detail {
  }
}
