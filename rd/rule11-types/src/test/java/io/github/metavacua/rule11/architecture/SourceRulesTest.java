package io.github.metavacua.rule11.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * Two rules that only the text of the source can answer. Design rule 3: every switch over a sealed type or an enum is exhaustive without a default
 * branch, so no source of domain, document, compose or render has a {@code default ->} or {@code default:} (except over an open selector, listed here
 * with the reason). Design rule 2: no {@code null} anywhere in the model, so none in shared, domain, document or compose.
 */
class SourceRulesTest {

  private static final Path SOURCE_ROOT = Path.of(System.getProperty("basedir", ".")).resolve("src/main/java");
  private static final String BASE = "io/github/metavacua/rule11/";

  private static final Pattern DEFAULT_BRANCH = JavaSourceTest.DEFAULT_BRANCH;
  private static final Pattern DEFAULT_THAT_THROWS_THE_PRECISE_EXCEPTION = Pattern.compile("\\bdefault\\b\\s*->\\s*throw\\s+new\\s+IllegalArgumentException\\s*\\(");
  private static final Pattern NULL_LITERAL = Pattern.compile("\\bnull\\b");

  /**
   * The only {@code default} branches that are allowed, by file, with the reason. A default is allowed over an open selector only, and it must throw
   * a precise exception. A file may be listed before it exists in this tree, because it arrives from another branch; once it exists, every default in it
   * must be the one described, and it must still have one.
   */
  private static final Map<String, String> DEFAULTS_OVER_AN_OPEN_SELECTOR = Map.of(
      BASE + "render/XhtmlTag.java",
      "heading(int level) switches over an int, which is an open selector and not an enum or a sealed type; its default throws IllegalArgumentException "
          + "for a heading level that has no tag",
      BASE + "render/akn/AknRenderer.java",
      "kind(Paragraph) switches over Paragraph, an interface that is not sealed (its implementors are the records of the document, and a renderer cannot know "
          + "a future one); its default throws IllegalArgumentException for a paragraph that it has no mapping for, instead of writing it without a mark",
      BASE + "render/akn/MetaReader.java",
      "element(XMLStreamReader) switches over the int type of a StAX event, which is an open selector; its default throws IllegalArgumentException for an "
          + "event that cannot be carried");

  private static List<JavaSource> sources(String... packages) {
    return JavaSource.under(SOURCE_ROOT, java.util.Arrays.stream(packages).map(p -> BASE + p).toList());
  }

  @Test
  void theSourceTreeIsWhereTheScanLooksForIt() {
    assertTrue(Files.isDirectory(SOURCE_ROOT.resolve(BASE)), "no source tree at " + SOURCE_ROOT.toAbsolutePath() + ": run the tests from the project directory");
    for (String p : List.of("domain", "document", "compose", "render", "shared")) {
      assertTrue(sources(p).size() >= 1, "the scan found no source file in " + p);
    }
    assertTrue(sources("domain").size() > 40 && sources("document").size() > 40, "the scan reads the whole of domain and document");
  }

  @Test
  void noSourceOfDomainDocumentComposeOrRenderHasADefaultBranchExceptOverAnOpenSelector() {
    List<String> problems = new ArrayList<>();
    for (JavaSource s : sources("domain", "document", "compose", "render")) {
      List<Integer> lines = s.linesMatching(DEFAULT_BRANCH);
      if (lines.isEmpty()) continue;
      String reason = DEFAULTS_OVER_AN_OPEN_SELECTOR.get(s.path().toString().replace('\\', '/'));
      if (reason == null) {
        for (int line : lines) problems.add(s.path() + ":" + line + " has a default branch: " + s.line(line));
      } else if (s.count(DEFAULT_THAT_THROWS_THE_PRECISE_EXCEPTION) != lines.size()) {
        problems.add(s.path() + " is allowed a default only if it throws IllegalArgumentException (" + reason + ")");
      }
    }
    assertEquals(List.of(), problems);
  }

  @Test
  void aFileThatIsListedAsAllowedADefaultAndExistsStillHasOne() {
    // A listed file that is not here yet is not an error (it may arrive from another branch); one that is here and has no default is a stale entry.
    for (String file : DEFAULTS_OVER_AN_OPEN_SELECTOR.keySet()) {
      Path path = SOURCE_ROOT.resolve(file);
      if (!Files.isRegularFile(path)) continue;
      JavaSource source = JavaSource.under(SOURCE_ROOT, List.of(file.substring(0, file.lastIndexOf('/')))).stream()
          .filter(s -> s.path().toString().replace('\\', '/').equals(file)).findFirst().orElseThrow();
      assertTrue(source.count(DEFAULT_BRANCH) >= 1, file + " is listed as allowed a default and has none: remove it from the list");
    }
  }

  @Test
  void theFileOfEveryListedDefaultThatExistsIsInAPackageThatTheScanReads() {
    for (String file : DEFAULTS_OVER_AN_OPEN_SELECTOR.keySet()) {
      assertTrue(List.of("domain/", "document/", "compose/", "render/").stream().anyMatch(p -> file.startsWith(BASE + p)), file + " is outside the packages that the scan reads");
    }
  }

  @Test
  void noSourceOfTheModelHasANullLiteral() {
    List<String> problems = new ArrayList<>();
    for (JavaSource s : sources("shared", "rule", "domain", "document", "compose")) {
      for (int line : s.linesMatching(NULL_LITERAL)) problems.add(s.path() + ":" + line + " has a null: " + s.line(line));
    }
    assertEquals(List.of(), problems);
  }
}
