package io.github.metavacua.rule11.verify;

import java.util.List;

import io.github.metavacua.rule11.render.xml.XmlElement;
import io.github.metavacua.rule11.render.xml.XmlNode;

/**
 * Builders for the patterns of RELAX NG, as {@link XmlElement} trees. They hold no state; they exist so that the grammar is built as a tree of elements
 * and written by the one XML writer of the project, and never put together as text.
 */
final class RngPatterns {

  private RngPatterns() { }

  static XmlElement define(String name, XmlNode... content) { return XmlElement.of(RngTag.DEFINE).attr("name", name).children(List.of(content)).build(); }

  static XmlElement element(String name, XmlNode... content) { return XmlElement.of(RngTag.ELEMENT).attr("name", name).children(List.of(content)).build(); }

  static XmlElement attribute(String name, XmlNode... content) { return XmlElement.of(RngTag.ATTRIBUTE).attr("name", name).children(List.of(content)).build(); }

  /** An attribute whose value is exactly the given text (an XML Schema {@code string}: white space is not normalised). */
  static XmlElement attributeValue(String name, String value) { return attribute(name, value(value)); }

  /** A value that is exactly the given text. */
  static XmlElement value(String text) { return XmlElement.of(RngTag.VALUE).attr("type", "string").text(text).build(); }

  static XmlElement text() { return XmlElement.of(RngTag.TEXT).build(); }

  static XmlElement empty() { return XmlElement.of(RngTag.EMPTY).build(); }

  static XmlElement ref(String name) { return XmlElement.of(RngTag.REF).attr("name", name).build(); }

  /** A string that matches a regular expression of XML Schema, exactly: white space is not normalised first. */
  static XmlElement stringPattern(String regex) {
    return XmlElement.of(RngTag.DATA).attr("type", "string").child(XmlElement.of(RngTag.PARAM).attr("name", "pattern").text(regex).build()).build();
  }

  /** One of the options; the empty list of options is not a choice and is refused. */
  static XmlElement choice(List<? extends XmlNode> options) {
    if (options.isEmpty()) throw new IllegalArgumentException("a choice has at least one option");
    return XmlElement.of(RngTag.CHOICE).children(options).build();
  }

  /** The items one after the other; a single item stands for itself and no item is the empty pattern. */
  static XmlElement group(List<? extends XmlNode> items) {
    if (items.isEmpty()) return empty();
    if (items.size() == 1 && items.get(0) instanceof XmlElement only) return only;
    return XmlElement.of(RngTag.GROUP).children(items).build();
  }

  /** The body, made optional, repeated or repeated at least once, according to the tag. */
  static XmlElement wrap(RngTag tag, XmlNode... body) { return XmlElement.of(tag).children(List.of(body)).build(); }

  /** A note for the reader of the grammar, in the annotation namespace of RELAX NG, which validators ignore. */
  static XmlElement documentation(String text) { return XmlElement.of(RngTag.DOCUMENTATION).text(text).build(); }
}
