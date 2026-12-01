package io.github.metavacua.rule11.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * {@link FileRelativeLinks}: a link, as the file in a directory holds it. The paths are those of the repository: the generated files are two directories below the root,
 * and every link of the data is a path from the root.
 */
class FileRelativeLinksTest {

  private static final Path ROOT = Path.of("/repository");
  private static final String MATTER = "docs/court-record/matters/platform-tos-constitutional-limits";
  private static final Path GENERATED = ROOT.resolve("rd/rule11-types/generated");

  private final FileRelativeLinks links = new FileRelativeLinks(ROOT, GENERATED);

  private static URI uri(String text) { return URI.create(text); }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
      MATTER + "/evidence/e.md,../../../" + MATTER + "/evidence/e.md",
      MATTER + "/README.md,../../../" + MATTER + "/README.md",
      MATTER + "/administrative-record/a/b.md#section,../../../" + MATTER + "/administrative-record/a/b.md#section",
      MATTER + "/evidence/e.md?x=1&y=2,../../../" + MATTER + "/evidence/e.md?x=1&y=2",
      MATTER + "/evidence/a%20b.md,../../../" + MATTER + "/evidence/a%20b.md",
      "./docs/evidence/../e.md,../../../docs/e.md",
      "README.md,../../../README.md",
      "docs/other/e.md,../../../docs/other/e.md",
      "rd/rule11-types/generated/e.md,e.md",
      "rd/rule11-types/e.md,../e.md",
      "../outside.md,../../../../outside.md"})
  void everyRelativeLinkIsAPathFromTheBaseMadeRelativeToTheDirectoryOfTheFile(String link, String href) {
    assertEquals(uri(href), links.href(uri(link)));
  }

  @Test
  void theFileCanBeInTheDirectoryItLinksIntoOrBelowIt() {
    FileRelativeLinks inTheMatter = new FileRelativeLinks(ROOT, ROOT.resolve(MATTER));
    assertEquals(uri("evidence/e.md"), inTheMatter.href(uri(MATTER + "/evidence/e.md")));
    FileRelativeLinks below = new FileRelativeLinks(ROOT, ROOT.resolve(MATTER).resolve("sub/dir"));
    assertEquals(uri("../../evidence/e.md"), below.href(uri(MATTER + "/evidence/e.md")));
  }

  @Test
  void theBaseIsWhatARelativeLinkIsRelativeToAndTheMetadataOfTheOriginalIsRelativeToTheDirectoryItWasIn() {
    FileRelativeLinks metadata = new FileRelativeLinks(ROOT.resolve(MATTER), GENERATED);
    assertEquals(uri("../../../" + MATTER + "/README.md"), metadata.href(uri("README.md")), "the reference to the matter, which the original certification has beside it");
    assertEquals(uri("../../../" + MATTER + "/evidence/e.md"), metadata.href(uri("evidence/e.md")));
    assertEquals(uri("../../../docs/court-record/matters/x.md"), metadata.href(uri("../x.md")), "a path above the directory is a path above it");
    assertEquals(uri("../../../README.md"), links.href(uri("README.md")), "and from the root of the repository the same name is another file");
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
      "//example.invalid/network-path",
      "/ontology/person/akn/IDLN.McLean",
      "#new-law",
      "?x=1"})
  void aUriAPathFromTheRootOfAServerAndAFragmentAreNotFilesOfTheRepositoryAndAreKept(String link) {
    assertEquals(uri(link), links.href(uri(link)));
  }

  @Test
  void aLinkThatIsNotAUriIsNotMadeAndSoThereIsNoneForThePolicyToRefuse() {
    assertThrows(IllegalArgumentException.class, () -> uri("evidence/a b.md"), "a space is written %20");
    assertThrows(IllegalArgumentException.class, () -> uri("https://example.invalid/?b=<2>"));
    assertThrows(IllegalArgumentException.class, () -> uri(" "));
    assertThrows(NullPointerException.class, () -> links.href(null));
  }

  @Test
  void theDirectoriesAreCheckedWhenThePolicyIsMade() {
    assertThrows(NullPointerException.class, () -> new FileRelativeLinks(null, ROOT));
    assertThrows(NullPointerException.class, () -> new FileRelativeLinks(ROOT, null));
    assertEquals(new FileRelativeLinks(ROOT, GENERATED), new FileRelativeLinks(Path.of("/repository/."), Path.of("/repository/x/../rd/rule11-types/generated")));
  }

  @Test
  void aPolicyThatKeepsTheLinksAsGivenChangesNothing() {
    for (String link : new String[] {"evidence/e.md", MATTER + "/evidence/e.md", "https://example.invalid/a", "#a"}) assertEquals(uri(link), LinkPolicy.AS_GIVEN.href(uri(link)));
  }
}
