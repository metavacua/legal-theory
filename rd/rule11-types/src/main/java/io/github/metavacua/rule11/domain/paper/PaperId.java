package io.github.metavacua.rule11.domain.paper;

import io.github.metavacua.rule11.shared.Checks;
import io.github.metavacua.rule11.shared.Id;

/** The identity of a paper. Two revisions of one paper share it; record equality compares every component, so identity is stated here. */
public record PaperId(String value) implements Id {

  public PaperId {
    Checks.identifier(value, "a paper id");
  }

  @Override public String toString() { return value; }
}
