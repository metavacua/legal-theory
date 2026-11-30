package io.github.metavacua.rule11.document;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;

/**
 * A document, read from the top: its nodes in document order (parents before their children), its headings, its sentences and its spans. The tests ask
 * these questions of every composed document, and a walk answers them once, from the structure and not from any rendering.
 */
public record DocumentWalk(Document<? extends SignaturePart> document) {

  public DocumentWalk {
    Objects.requireNonNull(document, "document");
  }

  /** Every node, the document itself first, then each node followed by its children. */
  public List<Node> nodes() {
    List<Node> all = new ArrayList<>();
    collect(document, all);
    return List.copyOf(all);
  }

  private static void collect(Node node, List<Node> into) {
    into.add(node);
    for (Node child : node.children()) collect(child, into);
  }

  /** Every node with its parent, in the same order; the parent of the document is empty. */
  public List<Placed> placed() {
    List<Placed> all = new ArrayList<>();
    place(document, Optional.empty(), all);
    return List.copyOf(all);
  }

  private static void place(Node node, Optional<Node> parent, List<Placed> into) {
    into.add(new Placed(node, parent));
    for (Node child : node.children()) place(child, Optional.of(node), into);
  }

  /** A node and the node that contains it. */
  public record Placed(Node node, Optional<Node> parent) { }

  /** The headings of the nodes that have one, in document order. */
  public List<Heading> headings() {
    return nodes().stream().flatMap(n -> n.heading().stream()).toList();
  }

  /** Every sentence, in document order. */
  public List<Sentence> sentences() {
    return nodes().stream().flatMap(n -> n.sentences().stream().map(s -> (Sentence) s)).toList();
  }

  /** The spans of every heading and of every clause of every sentence, in document order. */
  public List<Span> spans() {
    List<Span> spans = new ArrayList<>();
    for (Node n : nodes()) {
      n.heading().ifPresent(h -> h.spans().forEach(spans::add));
      for (Sentence s : n.sentences()) for (Clause c : s.clauses()) c.spans().forEach(spans::add);
    }
    return List.copyOf(spans);
  }
}
