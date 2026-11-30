package io.github.metavacua.rule11.domain.paper;

import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.regime.Regime;

/**
 * Where papers are kept. This is a port: the domain says what it needs from a store, and an adapter (the relational one) implements it. The domain
 * imports nothing about how papers are stored.
 *
 * <p>Every refusal is an unchecked exception, of one of four kinds. {@link IllegalArgumentException}: the store cannot hold what it was given.
 * {@link IllegalStateException}: the store holds something that the operation cannot go on from (a paper already stored, or rows that are not a paper).
 * {@link NullPointerException}: an argument is null. And a {@link RuntimeException} of the adapter's own, for a store that fails (it cannot be reached or
 * read, a table is missing): the adapter wraps what its database layer threw, so that callers of the port need not know the library. The adapter's own
 * exceptions are subclasses of the first two, so a caller can catch the kind without knowing the adapter.
 */
public interface PaperRepository {

  /**
   * The paper with this id, in the state it is in.
   *
   * @throws IllegalStateException if what is stored under the id is not a paper: rows that a constructor of the model refuses, a column that names no
   *                               alternative of the model, a reference to a row that is not there; nothing is repaired or skipped
   * @throws RuntimeException if the store could not be read
   */
  Optional<Paper<? extends Regime>> find(PaperId id);

  /** The ids of the factual contentions of a paper that carry any of the given topics. Topics label contentions for selection; the rule does not have them. */
  Set<FactId> factsOnTopics(PaperId id, Set<String> topics);

  /**
   * Stores a paper in the state it is in, the whole aggregate in one transaction: all of it is stored or none of it. A paper that is stored can be found
   * again, equal to the paper that was saved.
   *
   * @throws IllegalStateException if a paper with the same id is already stored: nothing is overwritten, and nothing is changed
   * @throws IllegalArgumentException if the store cannot hold the paper as it is, for example because it gives one id to two different items of evidence:
   *                                  a store never changes a paper to make it fit; nothing is stored
   * @throws RuntimeException if the store failed for a reason that is not the paper's
   */
  void save(Paper<? extends Regime> paper);
}
