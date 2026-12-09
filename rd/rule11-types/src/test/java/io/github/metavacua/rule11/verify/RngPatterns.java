package io.github.metavacua.rule11.verify;

import java.util.List;
import java.util.Objects;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Builders for the patterns of RELAX NG, as elements of one DOM of the JDK, which {@link io.github.metavacua.rule11.render.DomWriter} writes. They hold no
 * state but the document that the elements belong to, and they exist so that the grammar is built as a tree of elements and never put together as text.
 */
final class RngPatterns {

  /** The namespace of RELAX NG (ISO/IEC 19757-2). */
  static final String NAMESPACE = "http://relaxng.org/ns/structure/1.0";

  /** The namespace of the annotations that RELAX NG allows anywhere (a foreign element is ignored by validators). */
  static final String ANNOTATIONS = "http://relaxng.org/ns/compatibility/annotations/1.0";

  private final Document dom;

  RngPatterns(Document dom) { this.dom = Objects.requireNonNull(dom, "dom"); }

  /** An element of RELAX NG with the attributes given as names and values in turn, and the content. */
  Element pattern(String local, List<? extends Node> content, String... attributes) { return create(NAMESPACE, local, content, attributes); }

  private Element create(String namespace, String local, List<? extends Node> content, String... attributes) {
    Element e = dom.createElementNS(namespace, local);
    for (int i = 0; i < attributes.length; i += 2) e.setAttributeNS(null, attributes[i], attributes[i + 1]);
    for (Node child : content) e.appendChild(child);
    return e;
  }

  Element define(String name, Node... content) { return pattern("define", List.of(content), "name", name); }

  Element element(String name, Node... content) { return pattern("element", List.of(content), "name", name); }

  Element attribute(String name, Node... content) { return pattern("attribute", List.of(content), "name", name); }

  /** An attribute whose value is exactly the given text (an XML Schema {@code string}: white space is not normalised). */
  Element attributeValue(String name, String value) { return attribute(name, value(value)); }

  /** A value that is exactly the given text. */
  Element value(String text) {
    Element value = pattern("value", List.of(), "type", "string");
    value.setTextContent(text);
    return value;
  }

  Element text() { return pattern("text", List.of()); }

  Element empty() { return pattern("empty", List.of()); }

  Element ref(String name) { return pattern("ref", List.of(), "name", name); }

  /** A string that matches a regular expression of XML Schema, exactly: white space is not normalised first. */
  Element stringPattern(String regex) {
    Element param = pattern("param", List.of(), "name", "pattern");
    param.setTextContent(regex);
    return pattern("data", List.of(param), "type", "string");
  }

  /** One of the options; the empty list of options is not a choice and is refused. */
  Element choice(List<? extends Node> options) {
    if (options.isEmpty()) throw new IllegalArgumentException("a choice has at least one option");
    return pattern("choice", options);
  }

  /** The items one after the other; a single item stands for itself and no item is the empty pattern. */
  Element group(List<? extends Node> items) {
    if (items.isEmpty()) return empty();
    if (items.size() == 1 && items.get(0) instanceof Element only) return only;
    return pattern("group", items);
  }

  /** The body, made optional ({@code optional}), repeated ({@code zeroOrMore}) or repeated at least once ({@code oneOrMore}), according to the name. */
  Element wrap(String local, Node... body) { return pattern(local, List.of(body)); }

  /** A note for the reader of the grammar, in the annotation namespace of RELAX NG, which validators ignore. */
  Element documentation(String text) {
    Element note = create(ANNOTATIONS, "documentation", List.of());
    note.setTextContent(text);
    return note;
  }
}
