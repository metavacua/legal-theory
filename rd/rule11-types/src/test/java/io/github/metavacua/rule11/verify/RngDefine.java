package io.github.metavacua.rule11.verify;

import java.util.Objects;

import io.github.metavacua.rule11.render.xml.XmlElement;

/** A named definition of the grammar: its name, and the {@code define} element that holds it. */
record RngDefine(String name, XmlElement element) {
  RngDefine {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(element, "element");
  }
}
