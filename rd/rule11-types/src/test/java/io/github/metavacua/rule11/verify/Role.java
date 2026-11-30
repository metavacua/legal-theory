package io.github.metavacua.rule11.verify;

/** What a component of a record contributes to the document: a child node, a sentence, a group or choice that holds either, or only data (an id, a number, a span). */
enum Role {
  CHILD("child"), SENTENCE("sentence"), GROUP("group"), DATA("data");

  private final String label;

  Role(String label) { this.label = label; }

  /** The word used for this role in {@code spec/document-structure.tsv}. */
  String label() { return label; }
}
