package io.github.metavacua.rule11.domain.paper;

import io.github.metavacua.rule11.shared.Checks;
import io.github.metavacua.rule11.shared.Id;
import io.github.metavacua.rule11.shared.StructureId;

/**
 * The identity of a paper. Two revisions of one paper share it; record equality compares every component, so identity is stated here. It is the id of the document of the
 * paper, so it is not an id that the structure of a document gives one of its own nodes.
 */
public record PaperId(String value) implements Id {

  public PaperId {
    Checks.identifier(value, "a paper id");
    if (StructureId.uses(value)) throw new IllegalArgumentException("a paper id is not one that the structure of a document uses for a node of its own: '" + value + "'");
  }

  @Override public String toString() { return value; }
}
