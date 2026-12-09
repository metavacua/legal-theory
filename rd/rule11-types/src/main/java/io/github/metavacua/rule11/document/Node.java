package io.github.metavacua.rule11.document;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The view of a document that renderers use: every part, section, subsection and paragraph is a node. The structure of a document is NOT in this
 * interface; it is in the record types that implement it, whose components say what each node holds, in what order, and which alternatives it has.
 * A renderer needs only to walk what is there, so each node reports its level, its heading, and what it contains: other nodes, or, for a paragraph, sentences.
 */
public interface Node {

  /** The level at which this node stands. */
  Level level();

  /** A name for the node that is unique within its document: an identifier of the object it was made from, or a position in the rule. */
  String id();

  /** The node's heading, if it has one. */
  Optional<Heading> heading();

  /** The nodes this node contains, in order. Empty for a paragraph. */
  List<? extends Node> children();

  /** The sentences this node contains, in order. Empty unless this node is a paragraph. */
  List<? extends Sentence> sentences();

  /** This node and every node that it holds, directly or not, in document order: the node, then each of its children with all that they hold. */
  default Stream<Node> descendants() { return Stream.concat(Stream.of(this), children().stream().flatMap(Node::descendants)); }
}
