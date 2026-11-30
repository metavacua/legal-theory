package io.github.metavacua.rule11.document;

import io.github.metavacua.rule11.shared.NonEmpty;

/**
 * A sentence of a document. Each kind of sentence is a record whose components are what the sentence is made of and whose {@link #clauses()}
 * lay those out in the words of the rule. The interface is open because every kind of sentence is a sentence; where a sentence may stand is
 * decided by the paragraph types, which accept only the kinds that the rule puts there.
 */
public interface Sentence {

  /** The clauses of the sentence, in order. */
  NonEmpty<Clause> clauses();

  /** The sentence as running text. */
  default String text() {
    StringBuilder sb = new StringBuilder();
    for (Clause c : clauses()) sb.append(c.text());
    return sb.toString();
  }
}
