package io.github.metavacua.rule11.domain.factual;

import io.github.metavacua.rule11.shared.Checks;

/** The identity of a factual contention. */
public record FactId(String value) {

  public FactId {
    Checks.identifier(value, "a fact id");
  }

  @Override public String toString() { return value; }
}
