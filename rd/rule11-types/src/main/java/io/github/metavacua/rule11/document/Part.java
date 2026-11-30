package io.github.metavacua.rule11.document;

import java.util.List;

/** A node that is a part of the document: a subdivision of the rule, such as (a) or (b). It holds other nodes and no sentences. */
public interface Part extends Node {

  @Override default Level level() { return Level.PART; }

  @Override default List<? extends Sentence> sentences() { return List.of(); }
}
