package io.github.metavacua.rule11.render.xml;

import java.util.Objects;

import io.github.metavacua.rule11.shared.XmlChars;

/** Text in an element. It contains only characters that XML 1.0 allows. */
public record XmlText(String text) implements XmlNode {

  public XmlText {
    Objects.requireNonNull(text, "text");
    XmlChars.requireLegal(text);
  }
}
