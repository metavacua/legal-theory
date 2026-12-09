package io.github.metavacua.rule11.architecture;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The architecture rules of the project, for a root package. They are built for a root so that the same rules can be run over the real classes, where
 * they must hold, and over deliberately bad sample classes under another root, where each must fail: a rule that cannot fail proves nothing.
 *
 * <p>The packages are those of the design: {@code shared} and {@code rule} (value types and the vocabulary of the rule), {@code domain}, {@code document},
 * {@code compose}, {@code render} and {@code persistence}. Dependencies point inward. A rule about dependencies reads the classes that a class depends on from
 * the bytecode by the JDK's jdeps ({@link Dependencies}); a rule about the shape of a type asks {@link Class}. A package is named as {@code a.b..}, which is
 * {@code a.b} and every package below it. A rule that is about some classes fails if there are none, unless it says that it may be about none: a rule that
 * selects nothing proves nothing.
 */
final class ArchitectureRules {

  private final String root;

  ArchitectureRules(String root) { this.root = Objects.requireNonNull(root, "root"); }

  /** The package and its subpackages, as a package pattern. */
  private String pkg(String name) { return root + "." + name + ".."; }

  private String[] any(String... names) { return Arrays.stream(names).map(this::pkg).toArray(String[]::new); }

  private static String[] plus(String[] packages, String... more) {
    String[] all = Arrays.copyOf(packages, packages.length + more.length);
    System.arraycopy(more, 0, all, packages.length, more.length);
    return all;
  }

  // ------------------------------------------------------------------------------------------------ how a rule is made

  /** The classes that reside in one of the packages. */
  private static Predicate<Class<?>> inAny(String... patterns) {
    return c -> Arrays.stream(patterns).anyMatch(p -> Dependencies.matches(p, c.getPackageName()));
  }

  /** A rule about the classes that the predicate selects: each is given the problems that it has, and none selected is itself a problem unless {@code mayBeNone}. */
  private static Rule about(String description, boolean mayBeNone, Predicate<Class<?>> selected, BiFunction<Class<?>, Classes, List<String>> problems) {
    return new Rule(description, all -> {
      List<Class<?>> chosen = all.all().stream().filter(selected).toList();
      List<String> broken = new ArrayList<>();
      if (chosen.isEmpty() && !mayBeNone) broken.add("no class is selected, so the rule proves nothing");
      for (Class<?> c : chosen) broken.addAll(problems.apply(c, all));
      return broken;
    });
  }

  /** Each class that is selected depends only on classes that reside in the packages. */
  private static Rule onlyDependOn(String description, boolean mayBeNone, Predicate<Class<?>> selected, String... allowed) {
    Predicate<String> fine = name -> Arrays.stream(allowed).anyMatch(p -> Dependencies.matches(p, Dependencies.packageOf(name)));
    return about(description, mayBeNone, selected, (c, all) -> all.dependenciesOf(c).stream().filter(fine.negate())
        .map(name -> c.getName() + " depends on " + name + ", which is in none of " + String.join(", ", allowed)).toList());
  }

  /** No class that is selected depends on a class that resides in the packages. */
  private static Rule noneDependOn(String description, boolean mayBeNone, Predicate<Class<?>> selected, String... forbidden) {
    return about(description, mayBeNone, selected, (c, all) -> all.dependenciesOf(c).stream()
        .filter(name -> Arrays.stream(forbidden).anyMatch(p -> Dependencies.matches(p, Dependencies.packageOf(name))))
        .map(name -> c.getName() + " depends on " + name).toList());
  }

  // ------------------------------------------------------------------------------------------------ the direction of dependencies

  Rule sharedImportsOnlyJavaAndRule() {
    return onlyDependOn("shared imports only java.*, shared and rule", false, inAny(pkg("shared")), plus(any("shared", "rule"), "java.."));
  }

  Rule ruleImportsOnlyJava() {
    return onlyDependOn("rule imports only java.* and rule", false, inAny(pkg("rule")), plus(any("rule"), "java.."));
  }

  Rule domainImportsOnlyJavaSharedAndRule() {
    return onlyDependOn("domain imports only java.*, shared and rule", false, inAny(pkg("domain")), plus(any("domain", "shared", "rule"), "java.."));
  }

  Rule documentImportsOnlyJavaSharedAndRule() {
    return onlyDependOn("document imports only java.*, shared and rule", false, inAny(pkg("document")), plus(any("document", "shared", "rule"), "java.."));
  }

  Rule documentDoesNotKnowTheDomain() {
    return noneDependOn("document does not import domain", false, inAny(pkg("document")), pkg("domain"));
  }

  Rule renderImportsOnlyDocumentSharedAndRule() {
    // The JDK's XML (javax.xml, the DOM and SAX) is what the renderers write with; xmlIsUsedOnlyByRender() keeps it out of everything else.
    return onlyDependOn("render imports only document, shared and rule (besides java.* and the JDK's XML: javax.xml, org.w3c.dom, org.xml.sax)", false, inAny(pkg("render")),
        plus(any("render", "document", "shared", "rule"), "java..", "javax.xml..", "org.w3c.dom..", "org.xml.sax.."));
  }

  Rule renderDoesNotKnowTheDomainOrPersistence() {
    return noneDependOn("render does not import domain, compose or persistence", false, inAny(pkg("render")), any("domain", "persistence", "compose"));
  }

  Rule composeImportsOnlyDomainDocumentSharedAndRule() {
    return onlyDependOn("compose imports only domain, document, shared and rule (besides java.*)", false, inAny(pkg("compose")),
        plus(any("compose", "domain", "document", "shared", "rule"), "java.."));
  }

  Rule persistenceImportsOnlyDomainAndSharedAndTheirDrivers() {
    return onlyDependOn("persistence imports only domain and shared (and rule, java.* and javax.sql)", true, inAny(pkg("persistence")),
        plus(any("persistence", "domain", "shared", "rule"), "java..", "javax.sql.."));
  }

  /** The part of persistence that is rows and the mappers between rows and the model knows no database, and not the adapter. */
  Rule thePureHalfOfPersistenceKnowsNoDatabaseAndNotTheAdapter() {
    return onlyDependOn("persistence.row imports only domain, shared and rule (besides java.* and itself): no database, no adapter", false, inAny(pkg("persistence.row")),
        plus(any("persistence.row", "domain", "shared", "rule"), "java.."));
  }

  Rule persistenceDoesNotKnowTheDocumentTheComposerOrTheRenderers() {
    return noneDependOn("persistence does not import document, compose or render", false, inAny(pkg("persistence")), any("document", "compose", "render"));
  }

  Rule domainDoesNotKnowADatabase() {
    return noneDependOn("domain does not import java.sql, javax.sql or a driver", false, inAny(pkg("domain")), "java.sql..", "javax.sql..", "org.sqlite..");
  }

  Rule nothingInTheModelKnowsARendererAnAdapterOrTheWiring() {
    return noneDependOn("nothing in the model imports a renderer, an adapter or the wiring", true, inAny(any("shared", "rule", "domain", "document", "compose")),
        any("render", "persistence", "app"));
  }

  /** Only the wiring ({@code app}) and persistence itself know persistence. */
  Rule nothingOutsidePersistenceAndTheWiringKnowsPersistence() {
    return noneDependOn("nothing outside persistence and the wiring imports persistence", false, inAny(pkg("persistence"), pkg("app")).negate(), pkg("persistence"));
  }

  /** A class that depends on a class of another package of the project. */
  private record Edge(Class<?> from, String to) {
    String toPackage() { return Dependencies.packageOf(to); }
  }

  Rule noCyclesBetweenPackages() {
    return new Rule("no cycles between packages", all -> {
      List<Edge> between = all.all().stream().flatMap(c -> all.dependenciesOf(c).stream().map(name -> new Edge(c, name)))
          .filter(e -> !e.toPackage().equals(e.from().getPackageName()) && Dependencies.matches(root + "..", e.toPackage())).toList();
      Map<String, Set<String>> dependsOn = between.stream().collect(Collectors.groupingBy(e -> e.from().getPackageName(), Collectors.mapping(Edge::toPackage, Collectors.toSet())));
      // an edge lies on a cycle if the package that it leads to leads, directly or through others, back to the package that it starts in
      return between.stream().filter(e -> reachable(dependsOn, e.toPackage()).contains(e.from().getPackageName()))
          .map(e -> e.from().getName() + " depends on " + e.to() + ", and the package " + e.toPackage() + " depends, directly or not, on the package " + e.from().getPackageName()).toList();
    });
  }

  /** The packages that the package depends on, directly or through others. */
  private static Set<String> reachable(Map<String, Set<String>> edges, String from) {
    Set<String> seen = new HashSet<>();
    List<String> pending = new ArrayList<>(List.of(from));
    while (!pending.isEmpty()) {
      for (String next : edges.getOrDefault(pending.remove(pending.size() - 1), Set.of())) {
        if (seen.add(next)) pending.add(next);
      }
    }
    return seen;
  }

  // ------------------------------------------------------------------------------------------------ which package may use which library

  Rule onlyPersistenceMayUseJdbc() {
    return noneDependOn("only the persistence package imports java.sql", false, inAny(pkg("persistence")).negate(), "java.sql..", "javax.sql..", "org.sqlite..");
  }

  /** Only the package of the SQLite adapter, and not the rows and mappers beside it, imports the JDBC API. */
  Rule onlyThePackageOfTheSqliteAdapterMayUseJdbc() {
    return noneDependOn("only persistence.sqlite imports java.sql, javax.sql or a driver", false, inAny(pkg("persistence.sqlite")).negate(), "java.sql..", "javax.sql..", "org.sqlite..");
  }

  /** The JDK's XML ({@code javax.xml}, the DOM in {@code org.w3c.dom} and SAX in {@code org.xml.sax}) is used only by the render packages. */
  Rule xmlIsUsedOnlyByRender() {
    return noneDependOn("only render imports the JDK's XML (javax.xml, org.w3c.dom, org.xml.sax)", false, inAny(pkg("render")).negate(), "javax.xml..", "org.w3c.dom..", "org.xml.sax..");
  }

  // ------------------------------------------------------------------------------------------------ the shape of the types

  private static Stream<Field> fields(Class<?> c) { return Arrays.stream(c.getDeclaredFields()); }

  private static boolean mutable(Field f) { return !Modifier.isFinal(f.getModifiers()); }

  Rule noPublicMutableField() {
    return about("no class has a public mutable field", false, c -> fields(c).anyMatch(f -> Modifier.isPublic(f.getModifiers())),
        (c, all) -> fields(c).filter(f -> Modifier.isPublic(f.getModifiers()) && mutable(f)).map(f -> c.getName() + "." + f.getName() + " is public and not final").toList());
  }

  Rule noMutableStaticStateInTheModelAndItsAdapters() {
    return about("no static field of the model, the composer or the renderers is mutable", false,
        inAny(any("shared", "rule", "domain", "document", "compose", "render")).and(c -> fields(c).anyMatch(f -> Modifier.isStatic(f.getModifiers()))),
        (c, all) -> fields(c).filter(f -> Modifier.isStatic(f.getModifiers()) && mutable(f)).map(f -> c.getName() + "." + f.getName() + " is static and not final").toList());
  }

  /**
   * Every type of {@code domain} and {@code document} is a record, an enum, an interface (sealed or plain) or an annotation, except the classes in
   * {@code allowedClasses}, each of which the test that lists it must justify.
   */
  Rule domainAndDocumentTypesAreRecordsEnumsInterfacesAndAnnotations(List<String> allowedClasses) {
    return about("every type of domain and document is a record, an enum, an interface or an annotation (besides the listed classes)", false,
        inAny(any("domain", "document")).and(c -> !c.isAnonymousClass() && !allowedClasses.contains(c.getName())),
        (c, all) -> c.isRecord() || c.isEnum() || c.isInterface() || c.isAnnotation() ? List.of() : List.of(c.getName() + " is a plain class"));
  }

  /** A closed set of alternatives is a sealed interface with one record per alternative (an enum is allowed for a closed set of constants). */
  Rule sealedInterfacesPermitOnlyRecordsEnumsAndFurtherInterfaces() {
    return about("every sealed interface permits only records, enums and interfaces", false, c -> c.isInterface() && c.isSealed(),
        (c, all) -> Arrays.stream(c.getPermittedSubclasses()).filter(p -> !(p.isRecord() || p.isEnum() || p.isInterface()))
            .map(p -> c.getName() + " permits " + p.getName() + ", which is a plain class, not a record").toList());
  }

  /**
   * A class that is not a record, an enum or an interface and has only static methods is a namespace of functions. Design rule 4 allows a few stateless
   * helpers, and each one allowed is named by the test that lists it.
   */
  Rule staticOnlyClassesAreOnlyTheListedHelpers(List<String> allowedHelpers) {
    return about("no static-method namespaces except the listed stateless helpers", false,
        inAny(any("shared", "rule", "domain", "document", "compose", "render")).and(c -> !c.isInterface() && !c.isEnum() && !c.isRecord() && !c.isAnonymousClass()),
        (c, all) -> {
          List<Method> methods = Arrays.stream(c.getDeclaredMethods()).filter(m -> !m.isSynthetic()).toList();
          boolean onlyStatic = !methods.isEmpty() && methods.stream().allMatch(m -> Modifier.isStatic(m.getModifiers()));
          return onlyStatic && !allowedHelpers.contains(c.getName()) ? List.of(c.getName() + " has only static methods and is not an allowed helper") : List.of();
        });
  }

  Rule noClassIsNamedUtilHelperManagerOrImpl() {
    Pattern bad = Pattern.compile(".*(Util|Helper|Manager|Impl)s?");
    return about("no class has a name ending in Util, Helper, Manager or Impl", false, c -> true,
        (c, all) -> bad.matcher(c.getName()).matches() ? List.of(c.getName() + " has a name that ends in Util, Helper, Manager or Impl") : List.of());
  }

  /** Whether the class is, or has among its supertypes, the type with the name. */
  private static boolean isOrExtends(Class<?> c, String name) {
    return c != null && (c.getName().equals(name) || isOrExtends(c.getSuperclass(), name) || Arrays.stream(c.getInterfaces()).anyMatch(i -> isOrExtends(i, name)));
  }

  /** Seams are interfaces and each implementation is a final class: a renderer is not extended. */
  Rule renderersAreFinalClasses() {
    return finalImplementations("each implementation of Renderer is a final class", root + ".render.Renderer");
  }

  Rule repositoriesAreFinalClasses() {
    return finalImplementations("each implementation of PaperRepository is a final class", root + ".domain.paper.PaperRepository");
  }

  private static Rule finalImplementations(String description, String seam) {
    return about(description, true, c -> !c.isInterface() && isOrExtends(c, seam),
        (c, all) -> Modifier.isFinal(c.getModifiers()) ? List.of() : List.of(c.getName() + " implements " + seam + " and is not final"));
  }
}
