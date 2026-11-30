package io.github.metavacua.rule11.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.dependencies.SliceAssignment;
import com.tngtech.archunit.library.dependencies.SliceIdentifier;

/**
 * The architecture rules of the project, for a root package. They are built for a root so that the same rules can be run over the real classes, where
 * they must hold, and over deliberately bad sample classes under another root, where each must fail: a rule that cannot fail proves nothing.
 *
 * <p>The packages are those of the design: {@code shared} and {@code rule} (value types and the vocabulary of the rule), {@code domain}, {@code document},
 * {@code compose}, {@code render} (with {@code render.xml}) and {@code persistence}. Dependencies point inward.
 */
final class ArchitectureRules {

  private final String root;

  ArchitectureRules(String root) { this.root = Objects.requireNonNull(root, "root"); }

  /** The package and its subpackages, as an ArchUnit pattern. */
  private String pkg(String name) { return root + "." + name + ".."; }

  private String[] any(String... names) { return Arrays.stream(names).map(this::pkg).toArray(String[]::new); }

  private static String[] plus(String[] packages, String... more) {
    String[] all = Arrays.copyOf(packages, packages.length + more.length);
    System.arraycopy(more, 0, all, packages.length, more.length);
    return all;
  }

  // ------------------------------------------------------------------------------------------------ the direction of dependencies

  ArchRule sharedImportsOnlyJavaAndRule() {
    return classes().that().resideInAPackage(pkg("shared")).should().onlyDependOnClassesThat().resideInAnyPackage(plus(any("shared", "rule"), "java.."))
        .as("shared imports only java.*, shared and rule");
  }

  ArchRule ruleImportsOnlyJava() {
    return classes().that().resideInAPackage(pkg("rule")).should().onlyDependOnClassesThat().resideInAnyPackage(plus(any("rule"), "java.."))
        .as("rule imports only java.* and rule");
  }

  ArchRule domainImportsOnlyJavaSharedAndRule() {
    return classes().that().resideInAPackage(pkg("domain")).should().onlyDependOnClassesThat().resideInAnyPackage(plus(any("domain", "shared", "rule"), "java.."))
        .as("domain imports only java.*, shared and rule");
  }

  ArchRule documentImportsOnlyJavaSharedAndRule() {
    return classes().that().resideInAPackage(pkg("document")).should().onlyDependOnClassesThat().resideInAnyPackage(plus(any("document", "shared", "rule"), "java.."))
        .as("document imports only java.*, shared and rule");
  }

  ArchRule documentDoesNotKnowTheDomain() {
    return noClasses().that().resideInAPackage(pkg("document")).should().dependOnClassesThat().resideInAPackage(pkg("domain"))
        .as("document does not import domain");
  }

  ArchRule renderImportsOnlyDocumentSharedAndRule() {
    // The JDK's XML API (javax.xml) is allowed here; StAX in particular is restricted to render.xml by xmlStreamIsUsedOnlyByTheXmlWriter().
    return classes().that().resideInAPackage(pkg("render")).should().onlyDependOnClassesThat()
        .resideInAnyPackage(plus(any("render", "document", "shared", "rule"), "java..", "javax.xml.."))
        .as("render imports only document, shared and rule (besides java.* and the JDK's javax.xml)");
  }

  ArchRule renderDoesNotKnowTheDomainOrPersistence() {
    return noClasses().that().resideInAPackage(pkg("render")).should().dependOnClassesThat().resideInAnyPackage(any("domain", "persistence", "compose"))
        .as("render does not import domain, compose or persistence");
  }

  ArchRule composeImportsOnlyDomainDocumentSharedAndRule() {
    return classes().that().resideInAPackage(pkg("compose")).should().onlyDependOnClassesThat()
        .resideInAnyPackage(plus(any("compose", "domain", "document", "shared", "rule"), "java.."))
        .as("compose imports only domain, document, shared and rule (besides java.*)");
  }

  ArchRule persistenceImportsOnlyDomainAndSharedAndTheirDrivers() {
    return classes().that().resideInAPackage(pkg("persistence")).should().onlyDependOnClassesThat()
        .resideInAnyPackage(plus(any("persistence", "domain", "shared", "rule"), "java..", "javax.sql..", "org.jdbi.."))
        .allowEmptyShould(true)
        .as("persistence imports only domain and shared (and rule, java.sql and JDBI)");
  }

  ArchRule nothingInTheModelKnowsARendererAnAdapterOrTheWiring() {
    return noClasses().that().resideInAnyPackage(any("shared", "rule", "domain", "document", "compose")).should().dependOnClassesThat()
        .resideInAnyPackage(any("render", "persistence", "app"))
        .allowEmptyShould(true)
        .as("nothing in the model imports a renderer, an adapter or the wiring");
  }

  ArchRule noCyclesBetweenPackages() {
    return slices().assignedFrom(new ByPackage(root)).should().beFreeOfCycles()
        .as("no cycles between packages");
  }

  // ------------------------------------------------------------------------------------------------ which package may use which library

  ArchRule onlyPersistenceMayUseJdbc() {
    return noClasses().that().resideOutsideOfPackage(pkg("persistence")).should().dependOnClassesThat()
        .resideInAnyPackage("java.sql..", "javax.sql..", "org.jdbi..", "org.sqlite..")
        .as("only the persistence package imports java.sql or JDBI");
  }

  /**
   * Only {@code render.xml} imports {@code javax.xml.stream}: XML is written by the one writer there. A class outside it that has a reason to use StAX
   * (to read, say) is listed in {@code allowedOutsideRenderXml} by the test that lists it, with the reason.
   */
  ArchRule xmlStreamIsUsedOnlyByTheXmlWriter(List<String> allowedOutsideRenderXml) {
    return noClasses().that().resideOutsideOfPackage(pkg("render.xml"))
        .and(new com.tngtech.archunit.base.DescribedPredicate<JavaClass>("are not among the classes allowed to use StAX " + allowedOutsideRenderXml) {
          @Override public boolean test(JavaClass c) { return !allowedOutsideRenderXml.contains(c.getName()); }
        })
        .should().dependOnClassesThat().resideInAPackage("javax.xml.stream..")
        .as("only render.xml imports javax.xml.stream");
  }

  // ------------------------------------------------------------------------------------------------ the shape of the types

  ArchRule noPublicMutableField() {
    return fields().that().arePublic().should().beFinal().as("no class has a public mutable field");
  }

  ArchRule noMutableStaticStateInTheModelAndItsAdapters() {
    return fields().that().areStatic().and().areDeclaredInClassesThat().resideInAnyPackage(any("shared", "rule", "domain", "document", "compose", "render"))
        .should().beFinal().as("no static field of the model, the composer or the renderers is mutable");
  }

  /**
   * Every type of {@code domain} and {@code document} is a record, an enum, an interface (sealed or plain) or an annotation, except the classes in
   * {@code allowedClasses}, each of which the test that lists it must justify.
   */
  ArchRule domainAndDocumentTypesAreRecordsEnumsInterfacesAndAnnotations(List<String> allowedClasses) {
    return classes().that().resideInAnyPackage(any("domain", "document")).and().areNotAnonymousClasses()
        .and(new com.tngtech.archunit.base.DescribedPredicate<JavaClass>("are not among the allowed plain classes " + allowedClasses) {
          @Override public boolean test(JavaClass c) { return !allowedClasses.contains(c.getName()); }
        })
        .should(new ArchCondition<JavaClass>("be a record, an enum, an interface or an annotation") {
          @Override public void check(JavaClass c, ConditionEvents events) {
            boolean fine = c.isRecord() || c.isEnum() || c.isInterface() || c.isAnnotation();
            events.add(new SimpleConditionEvent(c, fine, c.getName() + (fine ? " is a record, an enum, an interface or an annotation" : " is a plain class")));
          }
        })
        .as("every type of domain and document is a record, an enum, an interface or an annotation (besides the listed classes)");
  }

  /** A closed set of alternatives is a sealed interface with one record per alternative (an enum is allowed for a closed set of constants). */
  ArchRule sealedInterfacesPermitOnlyRecordsEnumsAndFurtherInterfaces() {
    return classes().that().areInterfaces().and(new com.tngtech.archunit.base.DescribedPredicate<JavaClass>("are sealed") {
          @Override public boolean test(JavaClass c) { return c.reflect().isSealed(); }
        })
        .should(new ArchCondition<JavaClass>("permit only records, enums and interfaces") {
          @Override public void check(JavaClass c, ConditionEvents events) {
            for (Class<?> permitted : c.reflect().getPermittedSubclasses()) {
              boolean fine = permitted.isRecord() || permitted.isEnum() || permitted.isInterface();
              events.add(new SimpleConditionEvent(c, fine, c.getName() + " permits " + permitted.getName() + (fine ? "" : ", which is a plain class, not a record")));
            }
          }
        })
        .as("every sealed interface permits only records, enums and interfaces");
  }

  /**
   * A class that is not a record, an enum or an interface and has only static methods is a namespace of functions. Design rule 4 allows a few stateless
   * helpers, and each one allowed is named by the test that lists it.
   */
  ArchRule staticOnlyClassesAreOnlyTheListedHelpers(List<String> allowedHelpers) {
    return classes().that().resideInAnyPackage(any("shared", "rule", "domain", "document", "compose", "render")).and().areNotInterfaces().and().areNotEnums()
        .and().areNotRecords().and().areNotAnonymousClasses()
        .should(new ArchCondition<JavaClass>("have an instance method, or be one of the allowed helpers " + allowedHelpers) {
          @Override public void check(JavaClass c, ConditionEvents events) {
            List<JavaMethod> methods = c.getMethods().stream().filter(m -> !m.getModifiers().contains(JavaModifier.SYNTHETIC)).toList();
            boolean onlyStatic = !methods.isEmpty() && methods.stream().allMatch(m -> m.getModifiers().contains(JavaModifier.STATIC));
            boolean fine = !onlyStatic || allowedHelpers.contains(c.getName());
            events.add(new SimpleConditionEvent(c, fine, c.getName() + (fine ? " is not a namespace of static methods, or is an allowed helper" : " has only static methods and is not an allowed helper")));
          }
        })
        .as("no static-method namespaces except the listed stateless helpers");
  }

  ArchRule noClassIsNamedUtilHelperManagerOrImpl() {
    return noClasses().should().haveNameMatching(".*(Util|Helper|Manager|Impl)s?").as("no class has a name ending in Util, Helper, Manager or Impl");
  }

  /** Seams are interfaces and each implementation is a final class: a renderer is not extended. */
  ArchRule renderersAreFinalClasses() {
    return classes().that().implement(root + ".render.Renderer").and().areNotInterfaces().should().haveModifier(JavaModifier.FINAL)
        .allowEmptyShould(true)
        .as("each implementation of Renderer is a final class");
  }

  ArchRule repositoriesAreFinalClasses() {
    return classes().that().implement(root + ".domain.paper.PaperRepository").and().areNotInterfaces().should().haveModifier(JavaModifier.FINAL)
        .allowEmptyShould(true)
        .as("each implementation of PaperRepository is a final class");
  }

  /** Puts each class in the slice of its own package, so that a cycle between any two packages, subpackages included, is found. */
  private record ByPackage(String root) implements SliceAssignment {

    @Override
    public SliceIdentifier getIdentifierOf(JavaClass javaClass) {
      String name = javaClass.getPackageName();
      return name.equals(root) || name.startsWith(root + ".") ? SliceIdentifier.of(name) : SliceIdentifier.ignore();
    }

    @Override
    public String getDescription() { return "package"; }
  }
}
