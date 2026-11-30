package io.github.metavacua.rule11.render.akn;

import java.util.Objects;

import io.github.metavacua.rule11.render.xml.Tag;
import io.github.metavacua.rule11.shared.Checks;

/**
 * The name of an element that is carried as it was found rather than written by the renderer: the elements of the metadata block. It has the namespace
 * and the local name of the element it was read from, and says whether the element has text or mixed content, so that the writer adds no white space
 * inside it. The namespace is the empty string for an element that is in no namespace.
 */
record GenericTag(String namespace, String local, boolean inline) implements Tag {

  GenericTag {
    Objects.requireNonNull(namespace, "namespace");
    Checks.nonBlank(local, "the local name of an element");
  }
}
