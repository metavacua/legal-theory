package io.github.metavacua.rule11.compiletime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * "This must not compile", as tests. Each case is a directory of {@code src/test/resources/compiletime}: {@code Violation.java}, whose header names the
 * javac diagnostic key and the line that javac must report, and nothing else; and {@code Twin.java}, the same kind of code without the violation,
 * which must compile without a diagnostic. The harness compiles each against the main classes and compares key and line, so a source that fails for
 * another reason (a typo, a missing import) does not pass for the one that was meant.
 */
class CompileTimeCasesTest {

  /** The cases, in the order of the design's list of what the types forbid; a directory that is not listed here is a failure of {@link #everyCaseOnDiskIsListedAndEveryListedCaseIsOnDisk()}. */
  private static final List<String> CASES = List.of(
      "01-sign-a-signed-paper",
      "02-compose-a-california-paper",
      "03-unsigned-document-where-a-signed-one-is-required",
      "04-switch-over-paper-misses-an-alternative",
      "05-switch-over-warrant-misses-an-alternative",
      "06-switch-over-fact-support-misses-an-alternative",
      "07-switch-over-denial-basis-misses-an-alternative",
      "08-switch-over-signature-part-misses-an-alternative",
      "09-signers-of-an-unsigned-part",
      "10-new-implementor-of-a-sealed-interface",
      "11-sanctions-motion-over-an-unsigned-paper",
      "12-sanctions-motion-for-a-regime-without-a-safe-harbor",
      "13-paper-of-a-type-that-is-not-a-regime",
      "14-compose-a-paper-whose-regime-is-not-known-to-be-rule-11",
      "15-a-paper-under-one-rule-where-two-are-demanded");

  private final JavacHarness javac = JavacHarness.overMainClasses();

  /** A case file: the class it declares (its file name), its text, and what its header says javac must do. */
  private record CaseFile(String className, String text, String expect, long line) {

    static CaseFile read(String caseId, String className) {
      String resource = "/compiletime/" + caseId + "/" + className + ".java";
      try (InputStream in = CompileTimeCasesTest.class.getResourceAsStream(resource)) {
        if (in == null) throw new IllegalStateException("no such case file: " + resource);
        String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        String expect = null;
        long line = -1;
        for (String l : text.lines().toList()) {
          if (!l.startsWith("//")) break;
          if (l.startsWith("// expect:")) expect = l.substring("// expect:".length()).strip();
          if (l.startsWith("// line:")) line = Long.parseLong(l.substring("// line:".length()).strip());
        }
        if (expect == null) throw new IllegalStateException(resource + " has no '// expect:' header line");
        return new CaseFile(className, text, expect, line);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
  }

  @TestFactory
  Stream<DynamicTest> everyViolationIsRefusedWithTheKeyAndTheLineThatItsHeaderNames() {
    return CASES.stream().map(id -> dynamicTest(id + " is refused", () -> {
      CaseFile violation = CaseFile.read(id, "Violation");
      assertTrue(violation.expect().startsWith("compiler.err."), id + ": the header names the key of an error, not '" + violation.expect() + "'");
      assertTrue(violation.line() > 0, id + ": the header names the line");
      javac.assertRefused(violation.className(), violation.text(), violation.expect(), violation.line());
    }));
  }

  @TestFactory
  Stream<DynamicTest> everyViolationHasATwinThatCompilesWithoutAnyDiagnostic() {
    return CASES.stream().map(id -> dynamicTest(id + " has a twin that compiles", () -> {
      CaseFile twin = CaseFile.read(id, "Twin");
      assertEquals("compiles", twin.expect(), id + ": a twin says that it compiles");
      javac.assertCompiles(twin.className(), twin.text());
    }));
  }

  @Test
  void everyCaseOnDiskIsListedAndEveryListedCaseIsOnDisk() throws IOException, URISyntaxException {
    Path root = Path.of(CompileTimeCasesTest.class.getResource("/compiletime").toURI());
    try (Stream<Path> directories = Files.list(root)) {
      List<String> onDisk = directories.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList();
      assertEquals(CASES.stream().sorted().toList(), onDisk);
    }
    for (String id : CASES) {
      try (Stream<Path> files = Files.list(root.resolve(id))) {
        assertEquals(List.of("Twin.java", "Violation.java"), files.map(p -> p.getFileName().toString()).sorted().toList(), id + " has a violation and its twin, and nothing else");
      }
    }
  }

  @Test
  void theCasesCoverEveryClaimTheDesignMakesAboutWhatMustNotCompile() {
    // One case per claim of the design: signing twice; composing for a regime without Rule 11's words; a signed document required; a non-exhaustive switch
    // over each of the five sealed types; signers of an unsigned part; a third alternative; a motion over an unsigned paper; a motion
    // without a safe harbor; a paper under one rule where a method demands two. The numbers are the names of the directories, so a case cannot be dropped without
    // this list changing.
    assertEquals(15, CASES.size());
    assertEquals(5, CASES.stream().filter(c -> c.contains("-switch-over-")).count());
  }
}
