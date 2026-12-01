package io.github.metavacua.rule11.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Three rules that only the source can answer, read by javac's own parser ({@link SourceScan}). Design rule 3: every switch over a sealed type or an enum is
 * exhaustive without a default branch, so no source of domain, document, compose or render has a {@code default} label (except over an open selector, listed
 * here with the reason). Design rule 2: no {@code null} anywhere in the model, so none in shared, rule, domain, document or compose. And the rule of the records:
 * a component that is a collection is copied when the record is made, and a null is refused first by name ({@code Objects.requireNonNull(x, "x")}), in every package of
 * the project, so that a null says which component it was. The tests at the end give the rules sources that break them, a comment and a string that only say what the
 * rules forbid among them, and show that the rules report the breakers and nothing else.
 */
class SourceRulesTest {

  private static final Path SOURCE_ROOT = Path.of(System.getProperty("basedir", ".")).resolve("src/main/java");
  private static final String BASE = "io/github/metavacua/rule11/";

  /**
   * The only {@code default} branches that are allowed, by file, with the reason. A default is allowed over an open selector only, and it must throw
   * a precise exception. A file may be listed before it exists in this tree, because it arrives from another branch; once it exists, every default in it
   * must be the one described, and it must still have one.
   */
  private static final Map<String, String> DEFAULTS_OVER_AN_OPEN_SELECTOR = Map.of(
      BASE + "render/akn/AknRenderer.java",
      "kind(Paragraph) switches over Paragraph, an interface that is not sealed (its implementors are the records of the document, and a renderer cannot know "
          + "a future one); its default throws IllegalArgumentException for a paragraph that it has no mapping for, instead of writing it without a mark");

  private static final List<String> WITHOUT_DEFAULTS = List.of("domain", "document", "compose", "render");
  private static final List<String> WITHOUT_NULLS = List.of("shared", "rule", "domain", "document", "compose");
  private static final List<String> EVERY_PACKAGE = List.of("shared", "rule", "domain", "document", "compose", "render", "persistence", "app");

  private static List<Path> files(Path root, List<String> packages) {
    return packages.stream().flatMap(p -> SourceScan.javaFilesUnder(root.resolve(BASE + p)).stream()).toList();
  }

  /** The file as the rules name it: its path below the source root, with slashes. */
  private static String name(Path root, Path file) { return root.toAbsolutePath().normalize().relativize(file).toString().replace('\\', '/'); }

  /** The defaults in the scan that the rule does not allow: each, as {@code file:line}, with what is wrong. */
  private static List<String> defaultsNotAllowed(Path root, SourceScan.Result scan, Map<String, String> allowed) {
    List<String> problems = new ArrayList<>();
    for (SourceScan.Default d : scan.defaults()) {
      String name = name(root, d.file());
      if (!allowed.containsKey(name)) problems.add(name + ":" + d.line() + " has a default branch");
      else if (!d.throwsIllegalArgumentException()) problems.add(name + ":" + d.line() + " is allowed a default only if it throws IllegalArgumentException (" + allowed.get(name) + ")");
    }
    return problems;
  }

  /** The defensive copies in the scan that no named null check came before, each as {@code file:line} and the variable. */
  private static List<String> unnamedCopies(Path root, SourceScan.Result scan) {
    return scan.unnamedCopies().stream().map(c -> name(root, c.file()) + ":" + c.line() + " copies " + c.variable() + " and does not first refuse a null of it by name").toList();
  }

  /** The null literals in the scan, each as {@code file:line}. */
  private static List<String> nulls(Path root, SourceScan.Result scan) {
    return scan.nulls().stream().map(n -> name(root, n.file()) + ":" + n.line()).toList();
  }

  // ------------------------------------------------------------------------------------------------ the rules, over the sources of the project

  @Test
  void theSourceTreeIsWhereTheScanLooksForIt() {
    assertTrue(Files.isDirectory(SOURCE_ROOT.resolve(BASE)), "no source tree at " + SOURCE_ROOT.toAbsolutePath() + ": run the tests from the project directory");
    for (String p : List.of("domain", "document", "compose", "render", "shared")) {
      assertTrue(files(SOURCE_ROOT, List.of(p)).size() >= 1, "the scan found no source file in " + p);
    }
    assertTrue(files(SOURCE_ROOT, List.of("domain")).size() > 40 && files(SOURCE_ROOT, List.of("document")).size() > 40, "the scan reads the whole of domain and document");
  }

  @Test
  void noSourceOfDomainDocumentComposeOrRenderHasADefaultBranchExceptOverAnOpenSelector() {
    assertEquals(List.of(), defaultsNotAllowed(SOURCE_ROOT, SourceScan.of(files(SOURCE_ROOT, WITHOUT_DEFAULTS)), DEFAULTS_OVER_AN_OPEN_SELECTOR));
  }

  @Test
  void aFileThatIsListedAsAllowedADefaultAndExistsStillHasOne() {
    // A listed file that is not here yet is not an error (it may arrive from another branch); one that is here and has no default is a stale entry.
    for (String file : DEFAULTS_OVER_AN_OPEN_SELECTOR.keySet()) {
      Path path = SOURCE_ROOT.resolve(file);
      if (!Files.isRegularFile(path)) continue;
      assertTrue(!SourceScan.of(List.of(path)).defaults().isEmpty(), file + " is listed as allowed a default and has none: remove it from the list");
    }
  }

  @Test
  void theFileOfEveryListedDefaultThatExistsIsInAPackageThatTheScanReads() {
    for (String file : DEFAULTS_OVER_AN_OPEN_SELECTOR.keySet()) {
      assertTrue(WITHOUT_DEFAULTS.stream().anyMatch(p -> file.startsWith(BASE + p + "/")), file + " is outside the packages that the scan reads");
    }
  }

  @Test
  void noSourceOfTheModelHasANullLiteral() {
    assertEquals(List.of(), nulls(SOURCE_ROOT, SourceScan.of(files(SOURCE_ROOT, WITHOUT_NULLS))));
  }

  @Test
  void everyDefensiveCopyOfAGivenCollectionInTheProjectIsPrecededByAnNullCheckThatNamesIt() {
    List<Path> every = files(SOURCE_ROOT, EVERY_PACKAGE);
    assertTrue(every.size() > 190, "the scan reads every source of the project: " + every.size());
    assertEquals(List.of(), unnamedCopies(SOURCE_ROOT, SourceScan.of(every)));
  }

  // ------------------------------------------------------------------------------------------------ the rules have teeth

  /** Writes the source of a class {@code T} (lines are counted from 1 in the text as given) and returns the scan of it. */
  private static SourceScan.Result scan(Path dir, String source) throws IOException {
    Files.createDirectories(dir.resolve(BASE + "domain"));
    return SourceScan.of(List.of(Files.writeString(dir.resolve(BASE + "domain/T.java"), source)));
  }

  @Test
  void aDefaultArrowAndADefaultColonAndACaseNullDefaultAreReportedWithTheirLines(@TempDir Path dir) throws IOException {
    SourceScan.Result scan = scan(dir, """
        class T {
          int f(Object o, int x) {
            switch (o) {
              case null, default -> { }
            }
            switch (x) {
              case 1: break;
              default:
                break;
            }
            return switch (x) {
              case 1 -> 1;
              default -> 0;
            };
          }
        }
        """);
    assertEquals(List.of(BASE + "domain/T.java:4 has a default branch", BASE + "domain/T.java:8 has a default branch", BASE + "domain/T.java:13 has a default branch"),
        defaultsNotAllowed(dir, scan, Map.of()));
  }

  @Test
  void aCommentAStringATextBlockAndACharacterThatSayDefaultArrowAreNotReportedAndTheRealDefaultBesideThemIs(@TempDir Path dir) throws IOException {
    SourceScan.Result scan = scan(dir, """
        /** Every switch is exhaustive and has no default -> branch. */
        class T {
          // default -> is what we do not write
          /* default: neither */
          String a = "default -> in a string";
          String b = "an escaped \\" quote and default -> still inside";
          char c = '"';
          String d = \"\"\"
              default -> inside a text block
              \"\"\";
          int f(int x) { return switch (x) { case 1 -> 1; default -> 0; }; }
        }
        """);
    assertEquals(List.of(BASE + "domain/T.java:11 has a default branch"), defaultsNotAllowed(dir, scan, Map.of()));
  }

  @Test
  void aDefaultMethodOfAnInterfaceAndTheDefaultValueOfAnAnnotationAreNotBranches(@TempDir Path dir) throws IOException {
    SourceScan.Result scan = scan(dir, """
        interface T {
          default int f() { return 1; }
          @interface A { int value() default 1; }
        }
        """);
    assertEquals(List.of(), scan.defaults());
  }

  @Test
  void aDefaultThatIsListedIsLetThroughOnlyIfItThrowsTheIllegalArgumentExceptionAndOtherFilesAreNot(@TempDir Path dir) throws IOException {
    String precise = BASE + "domain/T.java";
    Map<String, String> allowed = Map.of(precise, "an open selector");
    assertEquals(List.of(), defaultsNotAllowed(dir, scan(dir, "class T { int f(int x) { return switch (x) { case 1 -> 1; default -> throw new IllegalArgumentException(\"no\"); }; } }"), allowed));
    assertEquals(List.of(precise + ":1 is allowed a default only if it throws IllegalArgumentException (an open selector)"),
        defaultsNotAllowed(dir, scan(dir, "class T { int f(int x) { return switch (x) { case 1 -> 1; default -> 0; }; } }"), allowed));
    assertEquals(List.of(precise + ":1 is allowed a default only if it throws IllegalArgumentException (an open selector)"),
        defaultsNotAllowed(dir, scan(dir, "class T { int f(int x) { return switch (x) { case 1 -> 1; default -> throw new IllegalStateException(\"no\"); }; } }"), allowed));
    assertEquals(List.of(BASE + "domain/T.java:1 has a default branch"),
        defaultsNotAllowed(dir, scan(dir, "class T { int f(int x) { return switch (x) { case 1 -> 1; default -> throw new IllegalArgumentException(\"no\"); }; } }"), Map.of("another/File.java", "x")));
  }

  @Test
  void aNullLiteralIsReportedWithItsLineAndANullInACommentOrAStringIsNot(@TempDir Path dir) throws IOException {
    SourceScan.Result scan = scan(dir, """
        class T {
          // null is forbidden
          String a = "null";
          Object b = null;
          Object c = (Object) null;
        }
        """);
    assertEquals(List.of(BASE + "domain/T.java:4", BASE + "domain/T.java:5"), nulls(dir, scan));
  }

  @Test
  void aCopyThatNoNamedNullCheckPrecedesIsReportedAndOneThatOneDoesPrecedeIsNot(@TempDir Path dir) throws IOException {
    SourceScan.Result scan = scan(dir, """
        import java.util.List;
        import java.util.Map;
        import java.util.Objects;
        import java.util.Set;
        record T(List<String> a, Set<String> b, Map<String, String> c, List<String> d, List<String> e, List<String> f) {
          T {
            Objects.requireNonNull(a, "a");
            a = List.copyOf(a);
            b = Set.copyOf(b);
            Objects.requireNonNull(c);
            c = Map.copyOf(c);
            Objects.requireNonNull(d, "other");
            d = List.copyOf(d);
            e = List.copyOf(e);
            Objects.requireNonNull(e, "e");
            Objects.requireNonNull(f, "f");
            f = List.copyOf(f);
            List<String> local = List.copyOf(f);
          }
          List<String> copy() { return List.copyOf(a); }
        }
        """);
    assertEquals(List.of(BASE + "domain/T.java:9 copies b and does not first refuse a null of it by name", BASE + "domain/T.java:11 copies c and does not first refuse a null of it by name",
        BASE + "domain/T.java:13 copies d and does not first refuse a null of it by name", BASE + "domain/T.java:14 copies e and does not first refuse a null of it by name"), unnamedCopies(dir, scan));
  }

  @Test
  void aSourceThatDoesNotParseIsAnErrorAndNotAnEmptyScan(@TempDir Path dir) {
    AssertionError error = org.junit.jupiter.api.Assertions.assertThrows(AssertionError.class, () -> scan(dir, "class T { int f( { }"));
    assertTrue(error.getMessage().contains("does not parse"), error.getMessage());
  }
}
