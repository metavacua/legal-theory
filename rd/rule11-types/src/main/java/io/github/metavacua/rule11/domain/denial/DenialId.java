package io.github.metavacua.rule11.domain.denial;

import io.github.metavacua.rule11.shared.Checks;

/** The identity of a denial of a factual contention. */
public record DenialId(String value) {

  public DenialId {
    Checks.identifier(value, "a denial id");
  }

  @Override public String toString() { return value; }
}
