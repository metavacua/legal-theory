package io.github.metavacua.rule11.render.xml;

/** The name of an element of a vocabulary: its namespace and its local name. Each vocabulary (XHTML, Akoma Ntoso) has a closed set of tags, as an enum. */
public interface Tag {

  /** The namespace URI of the vocabulary. */
  String namespace();

  /** The local name of the element. */
  String local();

  /** Whether the content of the element is text or mixed, so that the writer must not add or change white space inside it. */
  boolean inline();
}
