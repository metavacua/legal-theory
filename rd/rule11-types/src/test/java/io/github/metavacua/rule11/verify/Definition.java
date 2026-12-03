package io.github.metavacua.rule11.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.rule.ProvisionId;

/**
 * What the exporter read from one named structure of the document's types: a node record, a sentence record, a group record, or a sealed interface
 * (a choice). Each keeps the provisions of the rule named by its {@code @Provision} annotation.
 */
sealed interface Definition permits Definition.NodeDef, Definition.SentenceDef, Definition.GroupDef, Definition.ChoiceDef {

  /** The record or interface that was read. */
  Class<?> type();

  /** The provisions its {@code @Provision} annotation names, in the order written; empty if it has none. */
  List<ProvisionId> provisions();

  /** What kind of structure it is. */
  Kind kind();

  /** One component of a record, in declaration order. {@code shape} is the empty sequence for a component that is only data. */
  record Component(int position, String name, String javaType, Role role, Multiplicity multiplicity, Shape shape) {
    public Component {
      if (position < 1) throw new IllegalArgumentException("components are numbered from 1");
    }
  }

  /** A node record: a part, section, subsection or paragraph, or the document itself. Its content is other nodes, or, for a paragraph, sentences. */
  record NodeDef(Class<?> type, Level level, List<Component> components, List<ProvisionId> provisions) implements Definition {
    public NodeDef {
      components = List.copyOf(components);
      provisions = List.copyOf(provisions);
    }

    @Override public Kind kind() { return Kind.NODE; }

    /** The components that are structure, in order. */
    Shape content() { return contentOf(components); }
  }

  /** A sentence record. Its components are data: what it says is laid out as clauses and spans, which are the same for every sentence. */
  record SentenceDef(Class<?> type, List<Component> components, List<ProvisionId> provisions) implements Definition {
    public SentenceDef {
      components = List.copyOf(components);
      provisions = List.copyOf(provisions);
    }

    @Override public Kind kind() { return Kind.SENTENCE; }
  }

  /** A record that is neither node nor sentence but holds nodes or sentences, such as the group of sentences of one warrant. It has no element of its own. */
  record GroupDef(Class<?> type, List<Component> components, List<ProvisionId> provisions) implements Definition {
    public GroupDef {
      components = List.copyOf(components);
      provisions = List.copyOf(provisions);
    }

    @Override public Kind kind() { return Kind.GROUP; }

    /** The components that are structure, in order. */
    Shape content() { return contentOf(components); }
  }

  /** A sealed interface: exactly one of its permitted records or interfaces, in the alphabetical order of their names. */
  record ChoiceDef(Class<?> type, List<Class<?>> alternatives, List<ProvisionId> provisions) implements Definition {
    public ChoiceDef {
      alternatives = List.copyOf(alternatives);
      if (alternatives.isEmpty()) throw new IllegalArgumentException("a choice has at least one alternative");
      provisions = List.copyOf(provisions);
    }

    @Override public Kind kind() { return Kind.CHOICE; }
  }

  private static Shape contentOf(List<Component> components) {
    List<Shape> items = new ArrayList<>();
    for (Component c : components) if (c.role() != Role.DATA) items.add(c.shape());
    return new Shape.Sequence(items);
  }
}
