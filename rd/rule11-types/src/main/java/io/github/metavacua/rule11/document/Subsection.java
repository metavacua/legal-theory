package io.github.metavacua.rule11.document;

import java.util.List;

/** A node that is a subsection: a division of a section, such as the factual contentions that have evidentiary support. It holds other nodes and no sentences. */
public interface Subsection extends Node {

  @Override default Level level() { return Level.SUBSECTION; }

  @Override default List<? extends Sentence> sentences() { return List.of(); }
}
