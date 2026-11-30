package io.github.metavacua.rule11.render.xml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import io.github.metavacua.rule11.shared.XmlChars;

/** An element: its tag, its attributes in the order given, and its children. Attribute names and values are checked when the element is made. */
public record XmlElement(Tag tag, Map<String, String> attributes, List<XmlNode> children) implements XmlNode {

  private static final Pattern ATTRIBUTE_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_.:-]*");

  public XmlElement {
    Objects.requireNonNull(tag, "tag");
    Map<String, String> copy = new LinkedHashMap<>();
    attributes.forEach((k, v) -> {
      if (!ATTRIBUTE_NAME.matcher(k).matches()) throw new IllegalArgumentException("not an attribute name: " + k);
      copy.put(k, XmlChars.requireLegal(Objects.requireNonNull(v, k)));
    });
    attributes = java.util.Collections.unmodifiableMap(copy);
    children = List.copyOf(children);
  }

  public static Builder of(Tag tag) { return new Builder(tag); }

  /** Builds an element: {@code XmlElement.of(tag).attr("a", "b").text("x").child(e).build()}. */
  public static final class Builder {
    private final Tag tag;
    private final Map<String, String> attributes = new LinkedHashMap<>();
    private final List<XmlNode> children = new ArrayList<>();

    private Builder(Tag tag) { this.tag = tag; }

    public Builder attr(String name, String value) { attributes.put(name, value); return this; }
    public Builder text(String text) { children.add(new XmlText(text)); return this; }
    public Builder child(XmlNode node) { children.add(node); return this; }
    public Builder children(List<? extends XmlNode> nodes) { children.addAll(nodes); return this; }
    public XmlElement build() { return new XmlElement(tag, attributes, children); }
  }
}
