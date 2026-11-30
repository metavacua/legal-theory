package io.github.metavacua.rule11.domain.paper;

import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.regime.Regime;

/**
 * Where papers are kept. This is a port: the domain says what it needs from a store, and an adapter (the relational one) implements it. The domain
 * imports nothing about how papers are stored.
 */
public interface PaperRepository {

  /** The paper with this id, in the state it is in. */
  Optional<Paper<? extends Regime>> find(PaperId id);

  /** The ids of the factual contentions of a paper that carry any of the given topics. Topics label contentions for selection; the rule does not have them. */
  Set<FactId> factsOnTopics(PaperId id, Set<String> topics);
}
