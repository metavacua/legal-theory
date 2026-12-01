package io.github.metavacua.rule11.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** {@link FileRelativeLinks}: a link, as the file in a directory holds it. The paths are those of the repository: the generated files are two directories below the root. */
class FileRelativeLinksTest {

  private static final Path ROOT = Path.of("/repository");
  private static final String MATTER = "docs/court-record/matters/platform-tos-constitutional-limits";
  private static final String HERE = "../../../" + MATTER + "/";

  private final FileRelativeLinks links = new FileRelativeLinks(ROOT, ROOT.resolve(MATTER), ROOT.resolve("rd/rule11-types/generated"));

  @ParameterizedTest(name = "{0}")
  @CsvSource({
      MATTER + "/evidence/e.md,evidence/e.md",
      "evidence/e.md,evidence/e.md",
      "README.md,README.md",
      MATTER + "/administrative-record/a/b.md#section,administrative-record/a/b.md#section",
      "evidence/e.md#section,evidence/e.md#section",
      "evidence/e.md?x=1&y=2,evidence/e.md?x=1&y=2",
      "evidence/a%20b.md,evidence/a%20b.md",
      "./evidence/../evidence/e.md,evidence/e.md"})
  void aPathInTheMattersDirectoryIsRelativeToTheDirectoryOfTheFile(String link, String inTheMatter) {
    assertEquals(HERE + inTheMatter, links.href(link));
  }

  @Test
  void aPathThatTheFileIsInTheMattersDirectoryOfIsRelativeToThatDirectory() {
    FileRelativeLinks inTheMatter = new FileRelativeLinks(ROOT, ROOT.resolve(MATTER), ROOT.resolve(MATTER));
    assertEquals("evidence/e.md", inTheMatter.href(MATTER + "/evidence/e.md"));
    assertEquals("evidence/e.md", inTheMatter.href("evidence/e.md"));
    FileRelativeLinks below = new FileRelativeLinks(ROOT, ROOT.resolve(MATTER), ROOT.resolve(MATTER).resolve("sub/dir"));
    assertEquals("../../evidence/e.md", below.href("evidence/e.md"));
  }

  @Test
  void aPathThatIsNotInTheMattersDirectoryIsRelativeToTheMatterAndIsNotToldFromOneFromTheRoot() {
    assertEquals(HERE + "docs/other/e.md", links.href("docs/other/e.md"));
    assertEquals(HERE + "docs/court-record/matters/another-matter/evidence/e.md", links.href("docs/court-record/matters/another-matter/evidence/e.md"));
    assertEquals("../../../docs/court-record/matters/x.md", links.href("../x.md"), "a path above the matter's directory is a path above it");
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "https://www.anthropic.com/legal/consumer-terms",
      "http://example.invalid/page?a=1#b",
      "ni:///sha-256;XN6wVVdZZ56O-lgwqI4Q8b9hDe6f1UTJYYMQxDj8JGU",
      "mailto:someone@example.invalid",
      "urn:isbn:0451450523",
      "file:///docs/court-record/matters/platform-tos-constitutional-limits/evidence/e.md",
      "HTTPS://EXAMPLE.INVALID/UPPER",
      "tag:example.invalid,2000:a",
      "/ontology/person/akn/IDLN.McLean",
      "#new-law"})
  void aUriAPathFromTheRootOfAServerAndAFragmentAreNotFilesOfTheRepositoryAndAreKept(String link) {
    assertEquals(link, links.href(link));
  }

  @Test
  void aLinkThatIsNotAUriIsRefusedAndSoIsABlankOne() {
    assertThrows(IllegalArgumentException.class, () -> links.href("evidence/a b.md"));
    assertThrows(IllegalArgumentException.class, () -> links.href("https://example.invalid/?b=<2>"));
    assertThrows(IllegalArgumentException.class, () -> links.href(" "));
    assertThrows(IllegalArgumentException.class, () -> links.href(""));
    assertThrows(NullPointerException.class, () -> links.href(null));
  }

  @Test
  void theDirectoriesAreCheckedWhenThePolicyIsMade() {
    assertThrows(IllegalArgumentException.class, () -> new FileRelativeLinks(ROOT, Path.of("/elsewhere/matter"), ROOT));
    assertThrows(NullPointerException.class, () -> new FileRelativeLinks(null, ROOT, ROOT));
    assertThrows(NullPointerException.class, () -> new FileRelativeLinks(ROOT, null, ROOT));
    assertThrows(NullPointerException.class, () -> new FileRelativeLinks(ROOT, ROOT, null));
    assertEquals(new FileRelativeLinks(ROOT, ROOT.resolve(MATTER), ROOT), new FileRelativeLinks(Path.of("/repository/."), Path.of("/repository/docs/../" + MATTER), Path.of("/repository/x/..")));
  }
}
