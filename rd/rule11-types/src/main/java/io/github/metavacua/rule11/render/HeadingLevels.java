package io.github.metavacua.rule11.render;

import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.paper.Identity;

/**
 * How deep the heading of a node stands in the outline of a document, which is the same in every format that numbers its headings: the {@code h1} to {@code h5} of
 * XHTML and the one to five number signs of Markdown. The title of the paper, which is the heading of its identity, is the first; a part is the second, a section the
 * third, a subsection the fourth; and a paragraph is the fourth if it stands directly in a section and the fifth if it stands in a subsection. The identity is a section
 * only because it is made of a title and one paragraph, so it is known by its type and not by where it stands.
 */
final class HeadingLevels {

  /**
   * The depth of the heading of {@code node}, which stands in {@code parent}.
   *
   * @throws IllegalArgumentException for the document itself, which has no heading
   */
  int of(Node node, Node parent) {
    return switch (node.level()) {
      case DOCUMENT -> throw new IllegalArgumentException("the document is not headed: its nodes are");
      case PART -> 2;
      case SECTION -> node instanceof Identity ? 1 : 3;
      case SUBSECTION -> 4;
      case PARAGRAPH -> parent.level() == Level.SUBSECTION ? 5 : 4;
    };
  }
}
