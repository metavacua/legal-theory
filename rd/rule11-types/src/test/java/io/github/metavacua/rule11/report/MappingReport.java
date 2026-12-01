package io.github.metavacua.rule11.report;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.rule.Disposition;
import io.github.metavacua.rule11.rule.NotInRule;
import io.github.metavacua.rule11.rule.Outline;
import io.github.metavacua.rule11.rule.OutlineRow;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.rule.ProvisionId;
import io.github.metavacua.rule11.rule.RuleText;

/**
 * The enumerated mapping of Rule 11 to Java. For every row of the outline of the rule it lists the Java elements that carry the row by
 * {@link Provision} (an interface, a sealed interface, a class, a record, an enum, or an object: a static final constant), with the qualified name of
 * each, and the {@link RuleWords} constants that quote it. It also lists, kind by kind, every element that carries a provision, with the provisions it
 * carries, and the types of the model that carry none.
 *
 * <p>The report is built from the compiled classes and the outline file, and from nothing else: whatever is not annotated is not in the mapping. Its
 * {@link #problems()} are the properties that the mapping must have, and {@link #markdown()} is the table.
 */
public final class MappingReport {

  /** The kinds of Java element that can carry a phrase of the rule. */
  public enum Kind {
    INTERFACE("interface", "Interfaces (open, and annotations)"),
    SEALED_INTERFACE("sealed interface", "Sealed interfaces (closed sets of alternatives)"),
    CLASS("class", "Classes"),
    RECORD("record", "Records (immutable data)"),
    ENUM("enum", "Enums (closed vocabularies)"),
    OBJECT("object", "Objects (static final constants)");

    private final String label;
    private final String heading;

    Kind(String label, String heading) {
      this.label = label;
      this.heading = heading;
    }

    /** The word for the kind, as it stands in the coverage table. */
    public String label() { return label; }

    /** The heading of the section of the report that lists the elements of this kind. */
    public String heading() { return heading; }
  }

  /** An element of the model: a type or a constant, its kind, its qualified name, a short description of its shape, and the provisions it carries (none, for most). */
  public record Element(Kind kind, String name, String shape, List<ProvisionId> provisions) {

    public Element {
      Objects.requireNonNull(kind, "kind");
      Objects.requireNonNull(name, "name");
      Objects.requireNonNull(shape, "shape");
      provisions = List.copyOf(provisions);
    }

    /** The kind and the name, as the coverage table gives them. */
    public String described() { return kind.label() + " " + name; }
  }

  /** A type of the model that says that no phrase of the rule asks for it ({@link NotInRule}), and why. */
  public record Declared(Element element, String reason) {

    public Declared {
      Objects.requireNonNull(element, "element");
      Objects.requireNonNull(reason, "reason");
    }
  }

  private static final String ROOT = "io.github.metavacua.rule11";
  private static final List<String> MODEL_PACKAGES = List.of("shared", "rule", "domain", "document", "compose");
  private static final List<Disposition> MUST_BE_CARRIED =
      List.of(Disposition.MODELLED, Disposition.CONTENT_REQUIREMENT, Disposition.EVENT_RECORD, Disposition.SCOPE);

  private final Outline outline;
  private final List<Element> carriers;
  private final List<Declared> exceptions;
  private final List<Element> bare;
  private final List<String> structuralProblems;
  private final Set<ProvisionId> captionsUsed;

  private MappingReport(Outline outline, List<Element> carriers, List<Declared> exceptions, List<Element> bare, List<String> structuralProblems, Set<ProvisionId> captionsUsed) {
    this.outline = outline;
    this.carriers = carriers;
    this.exceptions = exceptions;
    this.bare = bare;
    this.structuralProblems = structuralProblems;
    this.captionsUsed = captionsUsed;
  }

  /**
   * Reads the mapping from the classes of the project.
   *
   * @param classes the main classes of the project (see {@code MainClasses})
   * @param outline the outline of the rule, as the file states it
   * @param captionsUsedByDocuments the captions of the rule that the headings of the composed documents use
   */
  public static MappingReport of(List<Class<?>> classes, Outline outline, Set<ProvisionId> captionsUsedByDocuments) {
    List<Element> carriers = new ArrayList<>();
    List<Declared> exceptions = new ArrayList<>();
    List<Element> bare = new ArrayList<>();
    List<String> problems = new ArrayList<>();
    for (Class<?> c : classes) {
      if (c.isAnonymousClass()) continue;
      Provision p = c.getAnnotation(Provision.class);
      NotInRule not = c.getAnnotation(NotInRule.class);
      if (p != null && not != null) problems.add(canonical(c) + " carries @Provision and @NotInRule: it is derived from a phrase of the rule, or it is not");
      if (p != null) carriers.add(element(c, List.of(p.value())));
      else if (not != null) exceptions.add(new Declared(element(c, List.of()), not.value()));
      else if (inModel(c)) bare.add(element(c, List.of()));
      for (Field f : c.getDeclaredFields()) {
        Provision fp = f.getAnnotation(Provision.class);
        if (fp == null) continue;
        if (Modifier.isStatic(f.getModifiers()) && Modifier.isFinal(f.getModifiers())) {
          carriers.add(new Element(Kind.OBJECT, canonical(c) + "." + f.getName(), simple(f.getGenericType().getTypeName()) + " (a fixed instance)", List.of(fp.value())));
        } else {
          problems.add(canonical(c) + "." + f.getName() + " carries @Provision and is not a static final constant: only a type or a constant carries a provision");
        }
      }
    }
    Comparator<Element> order = Comparator.comparing(Element::kind).thenComparing(Element::name);
    carriers.sort(order);
    exceptions.sort(Comparator.comparing(e -> e.element().name()));
    bare.sort(order);
    return new MappingReport(outline, List.copyOf(carriers), List.copyOf(exceptions), List.copyOf(bare), List.copyOf(problems), Set.copyOf(captionsUsedByDocuments));
  }

  private static boolean inModel(Class<?> c) {
    return MODEL_PACKAGES.stream().anyMatch(m -> c.getPackageName().equals(ROOT + "." + m) || c.getPackageName().startsWith(ROOT + "." + m + "."));
  }

  private static Element element(Class<?> c, List<ProvisionId> provisions) {
    Kind kind;
    String shape;
    if (c.isAnnotation()) {
      kind = Kind.INTERFACE;
      shape = "annotation";
    } else if (c.isInterface()) {
      kind = c.isSealed() ? Kind.SEALED_INTERFACE : Kind.INTERFACE;
      shape = c.isSealed()
          ? "sealed, permits " + Arrays.stream(c.getPermittedSubclasses()).map(Class::getSimpleName).sorted().collect(Collectors.joining(", "))
          : "open";
    } else if (c.isEnum()) {
      kind = Kind.ENUM;
      shape = Arrays.stream(c.getEnumConstants()).map(Object::toString).collect(Collectors.joining(", "));
    } else if (c.isRecord()) {
      kind = Kind.RECORD;
      shape = c.getRecordComponents().length == 0 ? "(no components)" : Arrays.stream(c.getRecordComponents()).map(RecordComponent::getName).collect(Collectors.joining(", "));
    } else {
      kind = Kind.CLASS;
      shape = (Modifier.isFinal(c.getModifiers()) ? "final" : "not final") + (c.getTypeParameters().length > 0 ? ", generic" : "");
    }
    return new Element(kind, canonical(c) + typeParameters(c), shape, provisions);
  }

  private static String canonical(Class<?> c) { return c.getCanonicalName() == null ? c.getName() : c.getCanonicalName(); }

  private static String typeParameters(Class<?> c) {
    TypeVariable<?>[] parameters = c.getTypeParameters();
    if (parameters.length == 0) return "";
    return Arrays.stream(parameters).map(tv -> {
      String bounds = Arrays.stream(tv.getBounds()).map(Type::getTypeName).map(MappingReport::simple).filter(s -> !s.equals("Object")).collect(Collectors.joining(" & "));
      return tv.getName() + (bounds.isEmpty() ? "" : " extends " + bounds);
    }).collect(Collectors.joining(", ", "<", ">"));
  }

  /** A type name without the qualifiers of its packages. */
  private static String simple(String typeName) { return typeName.replaceAll("\\b[a-z][a-z0-9_]*\\.", ""); }

  // ------------------------------------------------------------------------------------------------ what the report knows

  /** Every element that carries at least one provision, ordered by kind and name. */
  public List<Element> carriers() { return carriers; }

  /** The types of the model that carry no provision: vocabularies of the model that the rule does not list, and the words of the document. */
  public List<Element> typesWithoutProvision() { return bare; }

  /** The types that declare, with a reason, that no phrase of the rule asks for them ({@link NotInRule}), ordered by name. */
  public List<Declared> declaredExceptions() { return exceptions; }

  /** The elements that carry a provision of the outline, ordered by kind and name. */
  public List<Element> carriersOf(ProvisionId id) { return carriers.stream().filter(e -> e.provisions().contains(id)).toList(); }

  /** The {@link RuleWords} constants that quote a provision of the outline. */
  public List<RuleWords> quotationsOf(ProvisionId id) { return Arrays.stream(RuleWords.values()).filter(w -> w.provision() == id).toList(); }

  /** The captions that the headings of the composed documents use. */
  public Set<ProvisionId> captionsUsed() { return captionsUsed; }

  /**
   * Whether a constant of {@link RuleWords} quotes the whole caption: it names this row, and its fragment is the caption's words without the final full
   * stop (the case of the first letter does not matter).
   */
  public boolean captionIsQuoted(OutlineRow row) {
    String words = RuleText.normaliseKeepingCase(row.phrase()).replaceAll("\\.$", "");
    return quotationsOf(ProvisionId.of(row.id())).stream().anyMatch(w -> RuleText.normaliseKeepingCase(w.fragment()).equalsIgnoreCase(words)
        && w.fragment().substring(1).equals(words.substring(1)));
  }

  // ------------------------------------------------------------------------------------------------ what the mapping must satisfy

  /**
   * The ways in which the mapping falls short; empty when it does not. Every modelled phrase, content requirement, event record and scope row is carried by
   * at least one element; no external act of a court or a party is carried, or quoted in the words of a document; every caption that a document uses is
   * quoted by a {@link RuleWords} constant; every id that an annotation names is a row of the outline; and only types and constants carry provisions.
   */
  public List<String> problems() {
    List<String> problems = new ArrayList<>(structuralProblems);
    for (OutlineRow row : outline.rows()) {
      ProvisionId id;
      try {
        id = ProvisionId.of(row.id());
      } catch (IllegalArgumentException e) {
        problems.add("the outline row " + row.id() + " has no constant in ProvisionId");
        continue;
      }
      if (MUST_BE_CARRIED.contains(row.disposition()) && carriersOf(id).isEmpty()) problems.add(row.id() + " (" + row.disposition() + ") is not carried by any Java element");
      if (row.disposition() == Disposition.EXTERNAL_ACT) {
        if (!carriersOf(id).isEmpty()) problems.add(row.id() + " is an external act, and is carried by " + carriersOf(id).stream().map(Element::name).toList());
        if (!quotationsOf(id).isEmpty()) problems.add(row.id() + " is an external act, and is quoted by " + quotationsOf(id));
      }
      if (row.disposition() == Disposition.CAPTION && captionsUsed.contains(id) && !captionIsQuoted(row)) {
        problems.add(row.id() + " is a caption that a document uses, and no RuleWords constant quotes it");
      }
    }
    for (Element e : carriers) {
      for (ProvisionId id : e.provisions()) {
        if (outline.find(id.id()).isEmpty()) problems.add(e.name() + " carries " + id + ", which is not a row of the outline");
      }
    }
    for (ProvisionId used : captionsUsed) {
      if (outline.find(used.id()).map(r -> r.disposition() != Disposition.CAPTION).orElse(true)) problems.add(used.id() + " is given as a caption that a document uses and is not a caption row");
    }
    return List.copyOf(problems);
  }

  // ------------------------------------------------------------------------------------------------ the table

  /** The mapping as Markdown: the enumerated elements by kind, the types without provisions, the words of the rule, and the coverage of every outline row. */
  public String markdown() {
    StringBuilder md = new StringBuilder();
    md.append("# Mapping of Rule 11 to Java kinds\n\n");
    md.append("Generated by `io.github.metavacua.rule11.report.MappingReportTest` from the `@Provision` annotations of the compiled model and the `RuleWords` constants; ")
        .append("ids refer to `spec/rule11-outline.tsv`. An element is a type, or a static final constant (an *object*). An element *carries* a phrase of the rule if it is annotated with the phrase's id, and no more than that: ")
        .append("it says that it is made from the phrase, not that it models every word of it. Nothing here judges how any body would decide: ")
        .append("the acts of a court, a movant or a signer are not modelled, and no element carries them.\n\n");

    Map<Kind, List<Element>> byKind = new EnumMap<>(Kind.class);
    for (Kind k : Kind.values()) byKind.put(k, carriers.stream().filter(e -> e.kind() == k).toList());

    md.append("## Summary\n\n| kind | elements that carry a provision | types of the model that carry none |\n|---|---|---|\n");
    for (Kind k : Kind.values()) {
      md.append("| ").append(k.label()).append(" | ").append(byKind.get(k).size()).append(" | ").append(bare.stream().filter(e -> e.kind() == k).count()).append(" |\n");
    }
    md.append('\n');

    for (Kind k : Kind.values()) {
      List<Element> list = byKind.get(k);
      md.append("## ").append(k.heading()).append(" (").append(list.size()).append(")\n\n");
      if (list.isEmpty()) {
        md.append("None: no ").append(k.label()).append(" carries a provision of the rule. The ").append(k.label()).append("s of the model that carry none are listed below.\n\n");
        continue;
      }
      md.append("| # | Java | Shape | Rule 11 provision ids | Rule phrase(s) |\n|---|---|---|---|---|\n");
      int n = 0;
      for (Element e : list) {
        n++;
        md.append("| ").append(prefix(k)).append(n).append(" | `").append(e.name()).append("` | ").append(cell(e.shape())).append(" | ")
            .append(e.provisions().stream().map(ProvisionId::id).collect(Collectors.joining(", "))).append(" | ")
            .append(e.provisions().stream().map(p -> "“" + shorten(outline.row(p).phrase()) + "”").collect(Collectors.joining("; "))).append(" |\n");
      }
      md.append('\n');
    }

    md.append("## Types that the rule does not ask for, and why (").append(exceptions.size()).append(")\n\n");
    md.append("A part, section, paragraph or sentence of a document is derived from a phrase of the rule, or it says here why it is not: these types carry `@NotInRule` with their reason. ")
        .append("A type of the document that has neither annotation fails the build.\n\n");
    if (exceptions.isEmpty()) {
      md.append("None.\n\n");
    } else {
      md.append("| # | Java | Why the rule does not ask for it |\n|---|---|---|\n");
      int e = 0;
      for (Declared x : exceptions) {
        e++;
        md.append("| X").append(e).append(" | `").append(x.element().name()).append("` | ").append(cell(x.reason())).append(" |\n");
      }
      md.append('\n');
    }

    md.append("## Types of the model that carry no provision (").append(bare.size()).append(")\n\n");
    md.append("Vocabularies of the model that the rule does not list (kinds of authority, kinds of evidence, how a link was established), the value types, and the words ")
        .append("of the document (parts, sections, paragraphs, sentences, spans), which carry the rule's wording through `RuleWords` and not through an annotation.\n\n");
    for (Kind k : Kind.values()) {
      List<Element> list = bare.stream().filter(e -> e.kind() == k).toList();
      if (list.isEmpty()) continue;
      md.append("**").append(k.label()).append("** (").append(list.size()).append("): ")
          .append(list.stream().map(e -> "`" + e.name().replace(ROOT + ".", "") + "`").collect(Collectors.joining(", "))).append("\n\n");
    }

    md.append("## Words of the rule that a document uses (").append(RuleWords.values().length).append(" constants of RuleWords)\n\n");
    md.append("| # | constant | fragment | provision id | phrase of the provision |\n|---|---|---|---|---|\n");
    int w = 0;
    for (RuleWords words : RuleWords.values()) {
      w++;
      md.append("| W").append(w).append(" | `").append(words.name()).append("` | “").append(words.fragment()).append("” | ").append(words.provision().id()).append(" | “")
          .append(shorten(outline.row(words.provision()).phrase())).append("” |\n");
    }
    md.append('\n');

    md.append("## Captions that a document uses (").append(captionsUsed.size()).append(")\n\n");
    md.append("| id | caption | quoted by |\n|---|---|---|\n");
    for (ProvisionId id : captionsUsed.stream().sorted().toList()) {
      OutlineRow row = outline.row(id.id());
      md.append("| ").append(id.id()).append(" | ").append(row.phrase()).append(" | ")
          .append(captionIsQuoted(row) ? quotationsOf(id).stream().map(x -> "`" + x.name() + "`").collect(Collectors.joining(", ")) : "NOT QUOTED").append(" |\n");
    }
    md.append('\n');

    md.append("## Coverage of the outline (every phrase of the rule)\n\n");
    md.append("| id | disposition | phrase | carried by | quoted by (RuleWords) |\n|---|---|---|---|---|\n");
    Map<Disposition, Integer> tally = new LinkedHashMap<>();
    for (OutlineRow row : outline.rows()) {
      ProvisionId id = ProvisionId.of(row.id());
      List<Element> carried = carriersOf(id);
      String carriedBy;
      if (row.disposition() == Disposition.EXTERNAL_ACT) carriedBy = carried.isEmpty() ? "NOT MODELLED (an act of a court, a movant or a signer)" : "ERROR: carried by " + carried.stream().map(Element::described).toList();
      else if (carried.isEmpty()) carriedBy = row.disposition() == Disposition.CAPTION ? "caption" : "ERROR: not carried";
      else carriedBy = carried.stream().map(e -> e.kind().label() + " `" + e.name() + "`").collect(Collectors.joining("; "));
      String quotedBy = quotationsOf(id).stream().map(x -> "`" + x.name() + "`").collect(Collectors.joining(", "));
      tally.merge(row.disposition(), 1, Integer::sum);
      md.append("| ").append(row.id()).append(" | ").append(row.disposition()).append(" | ").append(shorten(row.phrase())).append(" | ").append(carriedBy).append(" | ").append(quotedBy).append(" |\n");
    }
    md.append("\nOutline rows by disposition: ").append(tally).append("\n\n");

    List<String> problems = problems();
    md.append("Checks: ").append(problems.isEmpty()
        ? "every modelled phrase, content requirement, event record and scope row is carried; no external act is carried or quoted; every caption that a document uses is quoted; every annotation id is a row of the outline."
        : problems.size() + " problems: " + problems).append('\n');
    return md.toString();
  }

  private static String prefix(Kind k) {
    return switch (k) {
      case INTERFACE -> "I";
      case SEALED_INTERFACE -> "S";
      case CLASS -> "C";
      case RECORD -> "R";
      case ENUM -> "E";
      case OBJECT -> "O";
    };
  }

  private static String cell(String s) { return s.replace("|", "/"); }

  private static String shorten(String s) {
    String t = cell(s);
    return t.length() <= 90 ? t : t.substring(0, 87) + "...";
  }
}
