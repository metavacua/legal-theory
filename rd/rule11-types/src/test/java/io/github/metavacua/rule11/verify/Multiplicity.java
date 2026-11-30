package io.github.metavacua.rule11.verify;

import java.util.List;

/**
 * How many times a component occurs where it stands in a record: exactly once, zero or one ({@code Optional<T>}), zero or more ({@code List<T>}), or one
 * or more ({@code List<T>}). These are the four multiplicities of a grammar, and they are all that the document's records use.
 */
enum Multiplicity {
  ONE("one"), OPTIONAL("optional"), MANY("many"), ONE_OR_MORE("one-or-more");

  private final String label;

  Multiplicity(String label) { this.label = label; }

  /** The word used for this multiplicity in {@code spec/document-structure.tsv}. */
  String label() { return label; }

  /** The multiplicity of something that occurs {@code inner} times inside something that occurs {@code this} many times. */
  Multiplicity then(Multiplicity inner) {
    return switch (this) {
      case ONE -> inner;
      case OPTIONAL -> switch (inner) {
        case ONE, OPTIONAL -> OPTIONAL;
        case MANY, ONE_OR_MORE -> MANY;
      };
      case MANY -> MANY;
      case ONE_OR_MORE -> switch (inner) {
        case ONE, ONE_OR_MORE -> ONE_OR_MORE;
        case OPTIONAL, MANY -> MANY;
      };
    };
  }
}
