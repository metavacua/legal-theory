package io.github.metavacua.rule11.domain.legal;

import io.github.metavacua.rule11.shared.Checks;

/** The identity of an authority. */
public record AuthorityId(String value) {

  public AuthorityId {
    Checks.identifier(value, "an authority id");
  }

  @Override public String toString() { return value; }
}
