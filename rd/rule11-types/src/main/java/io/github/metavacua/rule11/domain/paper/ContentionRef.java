package io.github.metavacua.rule11.domain.paper;

import java.util.Objects;

import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.shared.Id;

/**
 * A contention of a paper, of either kind, by its identity: a legal contention or a factual one. A text of the paper that names a contention by its number ("for the reasons
 * in contention 1") names one of the two, and the type says which.
 */
public sealed interface ContentionRef permits ContentionRef.Legal, ContentionRef.Factual {

  /** The identity of the contention. */
  Id id();

  /** A legal contention. */
  record Legal(ContentionId id) implements ContentionRef {
    public Legal {
      Objects.requireNonNull(id, "id");
    }
  }

  /** A factual contention. */
  record Factual(FactId id) implements ContentionRef {
    public Factual {
      Objects.requireNonNull(id, "id");
    }
  }
}
