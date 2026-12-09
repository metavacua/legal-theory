package io.github.metavacua.rule11.document;

import java.util.List;

/** A node that is a section: a paragraph of a subdivision of the rule, such as (b)(2). It holds other nodes and no sentences. */
public interface Section extends Node {

  @Override default Level level() { return Level.SECTION; }

  @Override default List<? extends Sentence> sentences() { return List.of(); }
}
