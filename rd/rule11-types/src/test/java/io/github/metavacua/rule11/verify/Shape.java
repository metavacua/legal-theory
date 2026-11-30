package io.github.metavacua.rule11.verify;

import java.util.List;
import java.util.Objects;

/**
 * The content model of a record of the document, as a regular expression over the structures it may hold: a reference to a named structure, a sequence, a
 * choice between alternatives, and a repetition. It is what a grammar says about the children of an element; here it is read from the components of a record.
 */
sealed interface Shape permits Shape.Ref, Shape.Sequence, Shape.Alternatives, Shape.Repeat {

  /** A named structure: a node record, a sentence record, a group record, or a sealed interface. */
  record Ref(Class<?> type) implements Shape {
    public Ref {
      Objects.requireNonNull(type, "type");
    }
  }

  /** The items in this order. An empty sequence is the empty content. */
  record Sequence(List<Shape> items) implements Shape {
    public Sequence {
      items = List.copyOf(items);
    }
  }

  /** Exactly one of the options. */
  record Alternatives(List<Shape> options) implements Shape {
    public Alternatives {
      options = List.copyOf(options);
      if (options.isEmpty()) throw new IllegalArgumentException("alternatives has at least one option");
    }
  }

  /** The body, repeated according to the multiplicity (which is never {@link Multiplicity#ONE}). */
  record Repeat(Shape body, Multiplicity multiplicity) implements Shape {
    public Repeat {
      Objects.requireNonNull(body, "body");
      Objects.requireNonNull(multiplicity, "multiplicity");
      if (multiplicity == Multiplicity.ONE) throw new IllegalArgumentException("a repetition is optional, many or one-or-more");
    }
  }
}
