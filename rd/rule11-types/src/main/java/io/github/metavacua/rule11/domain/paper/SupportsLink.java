package io.github.metavacua.rule11.domain.paper;

import java.util.Objects;

import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.legal.ContentionId;

/** A link from a legal contention to a factual contention it relies on. It decides what goes into a selection of a paper and asserts nothing in a document. */
public record SupportsLink(ContentionId legal, FactId fact, LinkBasis basis) {

  public SupportsLink {
    Objects.requireNonNull(legal, "legal");
    Objects.requireNonNull(fact, "fact");
    Objects.requireNonNull(basis, "basis");
  }
}
