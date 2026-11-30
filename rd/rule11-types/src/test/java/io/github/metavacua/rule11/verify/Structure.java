package io.github.metavacua.rule11.verify;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import io.github.metavacua.rule11.document.Level;

/**
 * The structure of the document's types, as the exporter read it: every node, sentence, group and choice reachable from the root record, in the order
 * in which a walk of the types meets them (the parent before its children, the components in the order they are declared), and the variants of the
 * root, one for each state that its type parameter allows.
 */
record Structure(Class<?> root, List<RootVariant> variants, List<Definition> definitions) {

  /** The root for one value of its type parameter: {@code Document<UnsignedPart>} is the variant "unsigned" with the content that has the unsigned part. */
  record RootVariant(String state, Class<?> argument, Shape content) {
    RootVariant {
      Objects.requireNonNull(state, "state");
      Objects.requireNonNull(argument, "argument");
      Objects.requireNonNull(content, "content");
    }
  }

  Structure {
    Objects.requireNonNull(root, "root");
    variants = List.copyOf(variants);
    definitions = List.copyOf(definitions);
  }

  /** The definition of a type; fails if the walk did not meet it. */
  Definition definition(Class<?> type) {
    for (Definition d : definitions) if (d.type() == type) return d;
    throw new IllegalArgumentException("the walk of the types did not meet " + type.getName());
  }

  /** The kind of a type that the walk met. */
  Kind kindOf(Class<?> type) { return definition(type).kind(); }

  /** The node definitions, in the order of the walk. */
  List<Definition.NodeDef> nodes() {
    List<Definition.NodeDef> out = new ArrayList<>();
    for (Definition d : definitions) if (d instanceof Definition.NodeDef n) out.add(n);
    return out;
  }

  /** The sentence definitions, in the order of the walk. */
  List<Definition.SentenceDef> sentences() {
    List<Definition.SentenceDef> out = new ArrayList<>();
    for (Definition d : definitions) if (d instanceof Definition.SentenceDef s) out.add(s);
    return out;
  }

  /** The group definitions, in the order of the walk. */
  List<Definition.GroupDef> groups() {
    List<Definition.GroupDef> out = new ArrayList<>();
    for (Definition d : definitions) if (d instanceof Definition.GroupDef g) out.add(g);
    return out;
  }

  /** The choice definitions, in the order of the walk. */
  List<Definition.ChoiceDef> choices() {
    List<Definition.ChoiceDef> out = new ArrayList<>();
    for (Definition d : definitions) if (d instanceof Definition.ChoiceDef c) out.add(c);
    return out;
  }

  /**
   * The nodes or sentences that a shape can hold, each with how many times it occurs there: groups are looked into and choices are alternatives, so a
   * sentence that is one of two warrants of a one-or-more list is "many". A type that occurs twice in the shape is "many".
   */
  Map<Class<?>, Multiplicity> reach(Shape shape, Kind wanted) {
    Map<Class<?>, Multiplicity> out = new LinkedHashMap<>();
    collect(shape, Multiplicity.ONE, wanted, out, new ArrayList<>());
    return out;
  }

  private void collect(Shape shape, Multiplicity context, Kind wanted, Map<Class<?>, Multiplicity> out, List<Class<?>> path) {
    switch (shape) {
      case Shape.Ref r -> {
        Definition d = definition(r.type());
        switch (d) {
          case Definition.NodeDef n -> note(n.kind(), r.type(), context, wanted, out);
          case Definition.SentenceDef s -> note(s.kind(), r.type(), context, wanted, out);
          case Definition.GroupDef g -> {
            if (path.contains(g.type())) throw new IllegalStateException("a group contains itself: " + g.type().getName());
            path.add(g.type());
            collect(g.content(), context, wanted, out, path);
            path.remove(path.size() - 1);
          }
          case Definition.ChoiceDef c -> {
            Multiplicity inChoice = c.alternatives().size() > 1 ? context.then(Multiplicity.OPTIONAL) : context;
            for (Class<?> alternative : c.alternatives()) collect(new Shape.Ref(alternative), inChoice, wanted, out, path);
          }
        }
      }
      case Shape.Sequence s -> {
        for (Shape item : s.items()) collect(item, context, wanted, out, path);
      }
      case Shape.Alternatives a -> {
        Multiplicity inChoice = a.options().size() > 1 ? context.then(Multiplicity.OPTIONAL) : context;
        for (Shape option : a.options()) collect(option, inChoice, wanted, out, path);
      }
      case Shape.Repeat rep -> collect(rep.body(), context.then(rep.multiplicity()), wanted, out, path);
    }
  }

  private static void note(Kind kind, Class<?> type, Multiplicity context, Kind wanted, Map<Class<?>, Multiplicity> out) {
    if (kind == wanted) out.merge(type, context, (before, now) -> Multiplicity.MANY);
  }

  /** The levels of the nodes that contain each node type directly; the content of the root is at the root's own level (for the document, the document level). */
  Map<Class<?>, Set<Level>> parentLevels() {
    Map<Class<?>, Set<Level>> out = new LinkedHashMap<>();
    Level rootLevel = ((Definition.NodeDef) definition(root)).level();
    for (RootVariant v : variants) {
      for (Class<?> child : reach(v.content(), Kind.NODE).keySet()) out.computeIfAbsent(child, k -> EnumSet.noneOf(Level.class)).add(rootLevel);
    }
    for (Definition.NodeDef n : nodes()) {
      for (Class<?> child : reach(n.content(), Kind.NODE).keySet()) out.computeIfAbsent(child, k -> EnumSet.noneOf(Level.class)).add(n.level());
    }
    return out;
  }
}
