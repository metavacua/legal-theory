package io.github.metavacua.rule11.verify;

import java.util.Objects;

import org.w3c.dom.Element;

/** A named definition of the grammar: its name, and the {@code define} element that holds it. */
record RngDefine(String name, Element element) {
  RngDefine {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(element, "element");
  }
}
