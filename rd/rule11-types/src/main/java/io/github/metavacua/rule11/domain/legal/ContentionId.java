package io.github.metavacua.rule11.domain.legal;

import io.github.metavacua.rule11.shared.Checks;

/** The identity of a legal contention. */
public record ContentionId(String value) {

  public ContentionId {
    Checks.identifier(value, "a contention id");
  }

  @Override public String toString() { return value; }
}
