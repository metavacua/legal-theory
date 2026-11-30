package io.github.metavacua.rule11.domain.factual;

import io.github.metavacua.rule11.shared.Checks;

/** The identity of an item of evidence. */
public record EvidenceId(String value) {

  public EvidenceId {
    Checks.identifier(value, "an evidence id");
  }

  @Override public String toString() { return value; }
}
