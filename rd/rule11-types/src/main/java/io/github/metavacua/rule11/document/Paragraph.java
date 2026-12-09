package io.github.metavacua.rule11.document;

import java.util.List;

/** A node that is a paragraph: it holds sentences and no other nodes. Every sentence of a document is in a paragraph. */
public interface Paragraph extends Node {

  @Override default Level level() { return Level.PARAGRAPH; }

  @Override default List<? extends Node> children() { return List.of(); }
}
