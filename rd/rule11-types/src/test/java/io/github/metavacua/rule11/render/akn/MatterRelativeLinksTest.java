package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MatterRelativeLinksTest {

  private static final String DIRECTORY = "docs/court-record/matters/platform-tos-constitutional-limits";
  private final MatterRelativeLinks links = new MatterRelativeLinks(DIRECTORY);

  @Test
  void aPathInTheMatterDirectoryLosesThePrefix() {
    assertEquals("evidence/anthropic-suspected-of-sabotaging-language-model-theory.md", links.href(DIRECTORY + "/evidence/anthropic-suspected-of-sabotaging-language-model-theory.md"));
    assertEquals("README.md", links.href(DIRECTORY + "/README.md"));
    assertEquals("administrative-record/a/b.md#section", links.href(DIRECTORY + "/administrative-record/a/b.md#section"));
  }

  @Test
  void aFinalSlashOnTheDirectoryMakesNoDifference() {
    assertEquals(new MatterRelativeLinks(DIRECTORY), new MatterRelativeLinks(DIRECTORY + "/"));
    assertEquals("evidence/e.md", new MatterRelativeLinks(DIRECTORY + "/").href(DIRECTORY + "/evidence/e.md"));
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "https://www.anthropic.com/legal/consumer-terms",
      "http://example.invalid/page",
      "ni:///sha-256;XN6wVVdZZ56O-lgwqI4Q8b9hDe6f1UTJYYMQxDj8JGU",
      "mailto:someone@example.invalid",
      "urn:isbn:0451450523",
      "file:///docs/court-record/matters/platform-tos-constitutional-limits/evidence/e.md",
      "HTTPS://EXAMPLE.INVALID/UPPER",
      "tag:example.invalid,2000:a"})
  void anAbsoluteUriIsKeptUnchanged(String uri) {
    assertEquals(uri, links.href(uri));
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "evidence/e.md",
      "../../../../README.md",
      "docs/court-record/matters/another-matter/evidence/e.md",
      "docs/court-record/matters/platform-tos-constitutional-limits-two/evidence/e.md",
      "docs/theory/a:b.md",
      DIRECTORY,
      DIRECTORY + "/"})
  void aPathThatIsNotInsideTheMatterDirectoryIsKeptUnchanged(String path) {
    assertEquals(path, links.href(path));
  }

  @Test
  void aBlankLinkIsRefusedAndSoIsABlankDirectory() {
    assertThrows(IllegalArgumentException.class, () -> links.href(" "));
    assertThrows(IllegalArgumentException.class, () -> new MatterRelativeLinks(""));
    assertThrows(NullPointerException.class, () -> new MatterRelativeLinks(null));
  }
}
