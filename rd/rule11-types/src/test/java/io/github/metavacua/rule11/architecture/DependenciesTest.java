package io.github.metavacua.rule11.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes;

/** The reading of what jdeps prints, and of the package patterns that the rules use: the little custom code that the architecture rules stand on. */
class DependenciesTest {

  @Test
  void anEdgeOfJdepsOutputIsReadFromTheLeftClassToTheRightClassAndTheLinesThatNameAnArchiveAreNot() {
    Map<String, Set<String>> read = Dependencies.parse("""
        classes -> java.base
        classes -> java.sql
           a.b.C                      -> a.b.C$D                                       classes
           a.b.C$D                    -> java.lang.Object                              java.base
           a.b.C$D                    -> java.sql.Connection                           java.sql
           a.b.E -> x.y.Missing    not found
        """);
    assertEquals(Map.of("a.b.C", Set.of("a.b.C$D"), "a.b.C$D", Set.of("java.lang.Object", "java.sql.Connection"), "a.b.E", Set.of("x.y.Missing")), read);
  }

  @Test
  void textThatHasNoEdgeIsNoDependency() {
    assertEquals(Map.of(), Dependencies.parse("classes -> java.base\nWarning: something\n\n"));
  }

  @Test
  void jdepsReadsTheClassFilesOfTheSamplesAndTheirNestedClasses() {
    Classes bad = Classes.under(Classes.directoryOf(BadSharedTypes.class), MainClasses.ROOT + ".architecture.bad");
    Class<?> imports = BadSharedTypes.ImportsDomain.class;
    assertTrue(bad.all().contains(imports), "the nested class is among the classes");
    Set<String> dependencies = bad.dependenciesOf(imports);
    assertTrue(dependencies.contains(MainClasses.ROOT + ".architecture.bad.domain.BadDomainTypes$Marker"), dependencies.toString());
    assertTrue(dependencies.contains("java.lang.Record"), "the JDK's classes are in the reading too: " + dependencies);
    assertFalse(bad.all().stream().anyMatch(c -> c.getName().endsWith("Test")), "no test class is among the samples");
  }

  @Test
  void aPackageIsNamedByItselfOrWithItsSubpackages() {
    assertTrue(Dependencies.matches("a.b..", "a.b"));
    assertTrue(Dependencies.matches("a.b..", "a.b.c.d"));
    assertFalse(Dependencies.matches("a.b..", "a.bc"), "a.bc is not below a.b");
    assertFalse(Dependencies.matches("a.b..", "a"));
    assertTrue(Dependencies.matches("a.b", "a.b"));
    assertFalse(Dependencies.matches("a.b", "a.b.c"));
    assertTrue(Dependencies.matches("java..", "java.util.function"));
    assertFalse(Dependencies.matches("java..", "javax.sql"));
  }

  @Test
  void thePackageOfAClassIsTheNameBeforeItsLastDotWhateverItsNestingIs() {
    assertEquals("a.b", Dependencies.packageOf("a.b.C"));
    assertEquals("a.b", Dependencies.packageOf("a.b.C$D$E"));
    assertEquals("", Dependencies.packageOf("C"));
  }
}
