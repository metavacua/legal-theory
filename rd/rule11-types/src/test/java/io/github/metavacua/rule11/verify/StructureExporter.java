package io.github.metavacua.rule11.verify;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Part;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Subsection;
import io.github.metavacua.rule11.domain.RecordSampler;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.rule.ProvisionId;

/**
 * Reads the structure of the document from the Java types, by reflection and nothing else: no instance is made and no renderer or composer is
 * consulted. From a root record it walks the components of every record it meets. A component that is a node record is exactly one child; an
 * {@code Optional<T>} is zero or one; a {@code List<T>} is zero or more; a {@code List<T>} is one or more; a sealed interface is a choice of its
 * permitted records; a record that holds nodes or sentences without being one is a group, whose content is inlined where it stands. Anything else (an
 * identifier, a number, a span) is data and adds no structure.
 *
 * <p>A type parameter of the root, such as the {@code P extends SignaturePart} of {@code Document<P>}, gives one variant of the root for each permitted
 * record of its bound: the document of an unsigned paper and the document of a signed one are different structures.
 */
final class StructureExporter {

  /** Reads the structure that starts at {@code root}, which must be a node record. */
  Structure export(Class<?> root) {
    if (!root.isRecord() || !Node.class.isAssignableFrom(root)) throw new IllegalArgumentException(root.getName() + " is not a record that implements Node");
    Walk walk = new Walk();
    walk.visit(root);
    List<Structure.RootVariant> variants = walk.variants(root);
    Structure structure = new Structure(root, variants, walk.definitions);
    validate(structure);
    return structure;
  }

  private static final RecordSampler SAMPLER = new RecordSampler();

  /**
   * How many times a component occurs, from the wrapper that its type is written in: {@code Optional}, {@code List}, or none. A list holds one or more
   * when the constructor of its record refuses an empty list in that place, and zero or more when it accepts one: the type {@code List} cannot say
   * which, so the constructor is asked.
   */
  static Multiplicity outerMultiplicity(RecordComponent component) {
    if (component.getGenericType() instanceof ParameterizedType p && p.getRawType() instanceof Class<?> raw) {
      if (raw == Optional.class) return Multiplicity.OPTIONAL;
      if (raw == List.class) return refusesAnEmptyList(component) ? Multiplicity.ONE_OR_MORE : Multiplicity.MANY;
    }
    return Multiplicity.ONE;
  }

  /** Whether the canonical constructor of the record that declares {@code component} throws {@link IllegalArgumentException} when that component is an empty list and every other component is valid. */
  private static boolean refusesAnEmptyList(RecordComponent component) {
    Class<?> record = component.getDeclaringRecord();
    RecordComponent[] all = record.getRecordComponents();
    int index = 0;
    while (!all[index].getName().equals(component.getName())) index++;
    try {
      SAMPLER.sampleRecordWith(record, index, List.of());
      return false;
    } catch (IllegalArgumentException refused) {
      return true;
    }
  }

  /** A list that stands outermost in a component is one or more, where the constructor says so; the shape read from the type alone says zero or more. */
  private static Shape withOuter(Shape shape, Multiplicity outer) {
    return shape instanceof Shape.Repeat r && r.multiplicity() == Multiplicity.MANY && outer == Multiplicity.ONE_OR_MORE ? new Shape.Repeat(r.body(), outer) : shape;
  }

  /** Every node holds nodes or sentences according to its level, and every heading level is determined by where the node stands. */
  private static void validate(Structure structure) {
    for (Definition.NodeDef n : structure.nodes()) {
      boolean paragraph = n.level() == Level.PARAGRAPH;
      if (paragraph && !structure.reach(n.content(), Kind.NODE).isEmpty()) throw new IllegalStateException("the paragraph " + n.type().getSimpleName() + " holds nodes");
      if (!paragraph && !structure.reach(n.content(), Kind.SENTENCE).isEmpty()) throw new IllegalStateException(n.type().getSimpleName() + " is not a paragraph but holds sentences");
    }
    for (Definition.SentenceDef s : structure.sentences()) {
      for (Definition.Component c : s.components()) {
        if (c.role() != Role.DATA) throw new IllegalStateException("the sentence " + s.type().getSimpleName() + " holds structure in " + c.name() + ": a sentence holds data only");
      }
    }
    for (Map.Entry<Class<?>, Set<Level>> e : structure.parentLevels().entrySet()) {
      if (e.getValue().size() != 1) throw new IllegalStateException(e.getKey().getSimpleName() + " stands at more than one level: " + e.getValue());
    }
  }

  private static final class Walk {
    private final List<Definition> definitions = new ArrayList<>();
    private final Set<Class<?>> seen = new HashSet<>();
    private final Set<Class<?>> probing = new HashSet<>();

    /** Describes a type and then, in order, the types it refers to: the parent comes before its children. */
    void visit(Class<?> type) {
      if (!seen.add(type)) return;
      Definition d = describe(type);
      definitions.add(d);
      for (Class<?> next : referencedBy(d)) visit(next);
    }

    List<Structure.RootVariant> variants(Class<?> root) {
      TypeVariable<?>[] parameters = root.getTypeParameters();
      List<Structure.RootVariant> out = new ArrayList<>();
      if (parameters.length == 0) {
        out.add(new Structure.RootVariant("", root, contentOf(root, Map.of())));
      } else if (parameters.length == 1) {
        for (Class<?> argument : leavesOf(parameters[0].getBounds()[0])) {
          out.add(new Structure.RootVariant(stateName(argument), argument, contentOf(root, Map.of(parameters[0], argument))));
        }
      } else {
        throw new IllegalArgumentException(root.getSimpleName() + " has more than one type parameter");
      }
      return out;
    }

    private Shape contentOf(Class<?> root, Map<TypeVariable<?>, Class<?>> binding) {
      List<Shape> items = new ArrayList<>();
      for (RecordComponent rc : root.getRecordComponents()) structural(rc.getGenericType(), binding).map(s -> withOuter(s, outerMultiplicity(rc))).ifPresent(items::add);
      return new Shape.Sequence(items);
    }

    /** The records at the leaves of a sealed hierarchy, in alphabetical order: {@code SignaturePart} has {@code SignedPart} and {@code UnsignedPart}. */
    private static List<Class<?>> leavesOf(Type bound) {
      if (!(bound instanceof Class<?> c)) throw new IllegalArgumentException("the bound of a type parameter is a class or interface: " + bound);
      List<Class<?>> out = new ArrayList<>();
      if (c.isSealed()) {
        for (Class<?> permitted : sortedPermitted(c)) out.addAll(leavesOf(permitted));
      } else {
        out.add(c);
      }
      out.sort(Comparator.comparing(Class::getSimpleName));
      return out;
    }

    /** "UnsignedPart" is the state "unsigned": the simple name without its suffix "Part", in lower case. */
    private static String stateName(Class<?> argument) {
      String name = argument.getSimpleName();
      if (name.endsWith("Part") && name.length() > 4) name = name.substring(0, name.length() - 4);
      return name.toLowerCase(Locale.ROOT);
    }

    private static List<Class<?>> sortedPermitted(Class<?> sealedInterface) {
      List<Class<?>> permitted = new ArrayList<>(List.of(sealedInterface.getPermittedSubclasses()));
      permitted.sort(Comparator.comparing(Walk::nestedName));
      return permitted;
    }

    // ------------------------------------------------------------------------------------------------ describing one type

    private Definition describe(Class<?> type) {
      List<ProvisionId> provisions = provisionsOf(type);
      if (type.isInterface()) {
        List<Class<?>> alternatives = sortedPermitted(type);
        for (Class<?> alternative : alternatives) {
          if (!alternative.isRecord() && !alternative.isInterface()) {
            throw new IllegalArgumentException(nestedName(alternative) + ", an alternative of " + nestedName(type) + ", is neither a record nor a sealed interface");
          }
        }
        return new Definition.ChoiceDef(type, alternatives, provisions);
      }
      List<Definition.Component> components = components(type);
      if (Node.class.isAssignableFrom(type)) return new Definition.NodeDef(type, levelOf(type), components, provisions);
      if (Sentence.class.isAssignableFrom(type)) return new Definition.SentenceDef(type, components, provisions);
      return new Definition.GroupDef(type, components, provisions);
    }

    private List<Definition.Component> components(Class<?> record) {
      List<Definition.Component> out = new ArrayList<>();
      int position = 0;
      for (RecordComponent rc : record.getRecordComponents()) {
        position++;
        Type generic = rc.getGenericType();
        Multiplicity outer = outerMultiplicity(rc);
        Optional<Shape> shape = structural(generic, Map.of()).map(s -> withOuter(s, outer));
        Role role = shape.map(Walk::roleOf).orElse(Role.DATA);
        out.add(new Definition.Component(position, rc.getName(), typeText(generic), role, outer, shape.orElseGet(() -> new Shape.Sequence(List.of()))));
      }
      return out;
    }

    private List<Class<?>> referencedBy(Definition d) {
      Set<Class<?>> out = new LinkedHashSet<>();
      switch (d) {
        case Definition.NodeDef n -> n.components().forEach(c -> refs(c.shape(), out));
        case Definition.GroupDef g -> g.components().forEach(c -> refs(c.shape(), out));
        case Definition.SentenceDef s -> { }
        case Definition.ChoiceDef c -> {
          for (Class<?> alternative : c.alternatives()) out.add(alternative);
        }
      }
      return new ArrayList<>(out);
    }

    private static void refs(Shape shape, Set<Class<?>> out) {
      switch (shape) {
        case Shape.Ref r -> out.add(r.type());
        case Shape.Sequence s -> s.items().forEach(i -> refs(i, out));
        case Shape.Repeat rep -> refs(rep.body(), out);
      }
    }

    private static Role roleOf(Shape shape) {
      return switch (shape) {
        case Shape.Ref r -> Node.class.isAssignableFrom(r.type()) ? Role.CHILD : Sentence.class.isAssignableFrom(r.type()) ? Role.SENTENCE : Role.GROUP;
        case Shape.Repeat rep -> roleOf(rep.body());
        case Shape.Sequence s -> Role.GROUP;
      };
    }

    private static List<ProvisionId> provisionsOf(Class<?> type) {
      Provision p = type.getAnnotation(Provision.class);
      return p == null ? List.of() : List.of(p.value());
    }

    private static Level levelOf(Class<?> node) {
      if (Paragraph.class.isAssignableFrom(node)) return Level.PARAGRAPH;
      if (Subsection.class.isAssignableFrom(node)) return Level.SUBSECTION;
      if (Section.class.isAssignableFrom(node)) return Level.SECTION;
      if (Part.class.isAssignableFrom(node)) return Level.PART;
      return Level.DOCUMENT;
    }

    // ------------------------------------------------------------------------------------------------ reading a component's type

    /** The structure that a type contributes, or empty if it is only data. */
    private Optional<Shape> structural(Type type, Map<TypeVariable<?>, Class<?>> binding) {
      if (type instanceof Class<?> c) return structuralClass(c);
      if (type instanceof ParameterizedType p) {
        Optional<Shape> body = structural(p.getActualTypeArguments()[0], binding);
        if (body.isEmpty()) return Optional.empty();
        Multiplicity m = wrapper((Class<?>) p.getRawType());
        return Optional.of(new Shape.Repeat(body.get(), m));
      }
      if (type instanceof TypeVariable<?> v) {
        Class<?> bound = binding.get(v);
        return structural(bound != null ? bound : v.getBounds()[0], binding);
      }
      throw new IllegalArgumentException("a component of a record of the document has a type that the exporter does not read: " + type);
    }

    private Optional<Shape> structuralClass(Class<?> c) {
      if (c.isPrimitive() || c.isEnum() || c.isArray() || c == String.class) return Optional.empty();
      boolean structure = Node.class.isAssignableFrom(c) || Sentence.class.isAssignableFrom(c);
      if (c.isInterface() && !c.isSealed()) {
        if (structure) throw new IllegalArgumentException(c.getName() + " is an open interface in the structure of the document: make it sealed");
        return Optional.empty();
      }
      if (c.isRecord() || (c.isInterface() && c.isSealed())) return holdsStructure(c) ? Optional.of(new Shape.Ref(c)) : Optional.empty();
      return Optional.empty();
    }

    /** Whether a record or sealed interface is, or holds, a node or a sentence. */
    private boolean holdsStructure(Class<?> c) {
      if (c.isRecord() && (Node.class.isAssignableFrom(c) || Sentence.class.isAssignableFrom(c))) return true;
      if (!probing.add(c)) return false;
      try {
        if (c.isInterface()) {
          if (!c.isSealed()) return false;
          for (Class<?> permitted : c.getPermittedSubclasses()) if (holdsStructure(permitted)) return true;
          return false;
        }
        if (!c.isRecord()) return false;
        for (RecordComponent rc : c.getRecordComponents()) if (holdsStructureIn(rc.getGenericType())) return true;
        return false;
      } finally {
        probing.remove(c);
      }
    }

    private boolean holdsStructureIn(Type type) {
      if (type instanceof Class<?> c) return holdsStructure(c);
      if (type instanceof ParameterizedType p) return holdsStructureIn(p.getActualTypeArguments()[0]);
      if (type instanceof TypeVariable<?> v) return holdsStructureIn(v.getBounds()[0]);
      return false;
    }

    private static Multiplicity wrapper(Class<?> raw) {
      if (raw == Optional.class) return Multiplicity.OPTIONAL;
      if (raw == List.class) return Multiplicity.MANY;
      throw new IllegalArgumentException("a record of the document holds structure in " + raw.getName() + "; only Optional and List are read");
    }

    private static String typeText(Type type) {
      if (type instanceof Class<?> c) return nestedName(c);
      if (type instanceof ParameterizedType p) {
        StringBuilder sb = new StringBuilder(typeText(p.getRawType())).append('<');
        Type[] args = p.getActualTypeArguments();
        for (int i = 0; i < args.length; i++) sb.append(i == 0 ? "" : ", ").append(typeText(args[i]));
        return sb.append('>').toString();
      }
      if (type instanceof TypeVariable<?> v) return v.getName() + " extends " + typeText(v.getBounds()[0]);
      return type.getTypeName();
    }

    static String nestedName(Class<?> c) {
      return c.getEnclosingClass() == null ? c.getSimpleName() : nestedName(c.getEnclosingClass()) + "." + c.getSimpleName();
    }
  }
}
