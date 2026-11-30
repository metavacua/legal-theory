package io.github.metavacua.rule11.compiletime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import io.github.metavacua.rule11.compiletime.JavacHarness.Finding;

/**
 * The harness itself: it must see what javac says, and it must fail when what javac says is not what the test expects. A harness that passed on any
 * failure to compile would pass on a typo, so each way of being wrong is shown to be caught.
 */
class JavacHarnessTest {

  private final JavacHarness javac = JavacHarness.overMainClasses();

  private static final String CLEAN = """
      import io.github.metavacua.rule11.shared.NonEmpty;

      class Clean {
        NonEmpty<String> one() {
          return NonEmpty.of("one");
        }
      }
      """;

  /** The same call with a typo in the name of the method: one error, on line 5. */
  private static final String TYPO = """
      import io.github.metavacua.rule11.shared.NonEmpty;

      class Typo {
        NonEmpty<String> one() {
          return NonEmpty.off("one");
        }
      }
      """;

  @Test
  void aCleanSourceHasNoDiagnosticAndIsAccepted() {
    assertEquals(List.of(), javac.analyse("Clean", CLEAN));
    javac.assertCompiles("Clean", CLEAN);
  }

  @Test
  void aTypoIsReportedWithItsKeyAndLine() {
    List<Finding> findings = javac.analyse("Typo", TYPO);
    assertEquals(1, findings.size(), findings.toString());
    assertEquals("compiler.err.cant.resolve.location.args", findings.get(0).key());
    assertEquals(5, findings.get(0).line());
    javac.assertRefused("Typo", TYPO, "compiler.err.cant.resolve.location.args", 5);
  }

  @Test
  void aRefusalForAnotherReasonIsNotAccepted() {
    // The typo is not "a method that cannot be applied": a test that only asked "does it fail?" would take it for the case it expects.
    assertThrows(AssertionFailedError.class, () -> javac.assertRefused("Typo", TYPO, "compiler.err.cant.apply.symbol", 5));
  }

  @Test
  void aRefusalAtAnotherLineIsNotAccepted() {
    assertThrows(AssertionFailedError.class, () -> javac.assertRefused("Typo", TYPO, "compiler.err.cant.resolve.location.args", 4));
  }

  @Test
  void aSourceThatCompilesIsNotARefusal() {
    assertThrows(AssertionFailedError.class, () -> javac.assertRefused("Clean", CLEAN, "compiler.err.cant.resolve.location.args", 5));
  }

  @Test
  void aSourceThatDoesNotCompileIsNotAcceptedAsOneThatDoes() {
    assertThrows(AssertionFailedError.class, () -> javac.assertCompiles("Typo", TYPO));
  }

  @Test
  void twoViolationsInOneSourceAreNotAcceptedAsOne() {
    String two = """
        import io.github.metavacua.rule11.shared.NonEmpty;

        class Two {
          NonEmpty<String> a() { return NonEmpty.off("a"); }
          NonEmpty<String> b() { return NonEmpty.off("b"); }
        }
        """;
    assertEquals(2, javac.analyse("Two", two).size());
    assertThrows(AssertionFailedError.class, () -> javac.assertRefused("Two", two, "compiler.err.cant.resolve.location.args", 4));
  }

  @Test
  void aWarningIsAFindingBecauseTheBuildTurnsWarningsIntoErrors() {
    String raw = """
        import java.util.List;

        class Raw {
          List list;
        }
        """;
    List<Finding> findings = javac.analyse("Raw", raw);
    assertEquals(1, findings.size(), findings.toString());
    assertEquals(javax.tools.Diagnostic.Kind.WARNING, findings.get(0).kind());
    assertEquals("compiler.warn.raw.class.use", findings.get(0).key());
    assertThrows(AssertionFailedError.class, () -> javac.assertCompiles("Raw", raw));
  }

  @Test
  void aSyntaxErrorIsReportedAndDoesNotStopTheHarness() {
    String syntax = """
        class Syntax {
          int x = ;
        }
        """;
    List<Finding> findings = javac.analyse("Syntax", syntax);
    assertTrue(findings.stream().anyMatch(f -> f.key().startsWith("compiler.err.")), findings.toString());
    assertEquals(2, findings.get(0).line());
  }

  @Test
  void theMainClassesAreOnTheClassPathAndTheTestClassesAreNot() {
    String mainOnly = """
        class UsesTestClass {
          Object f() { return new io.github.metavacua.rule11.support.Fixtures(); }
        }
        """;
    // Fixtures lives in the test classes: a snippet must see the model, not the tests, or a case could pass because of a test helper.
    javac.assertRefused("UsesTestClass", mainOnly, "compiler.err.doesnt.exist", 2);
  }
}
