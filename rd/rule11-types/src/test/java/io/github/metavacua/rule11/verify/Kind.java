package io.github.metavacua.rule11.verify;

/**
 * What a named structure of the document is. A node is a record that implements {@code Node}; a sentence is a record that implements {@code Sentence};
 * a group is any other record that holds nodes or sentences (it adds no element of its own: its content is inlined where it stands); a choice is a sealed
 * interface, standing for exactly one of its permitted records.
 */
enum Kind {
  NODE("node"), SENTENCE("sentence"), GROUP("group"), CHOICE("choice");

  private final String label;

  Kind(String label) { this.label = label; }

  /** The word that names this kind in the documentation of the generated grammar. */
  String label() { return label; }
}
