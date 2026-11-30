package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Two validators that are neither ours nor libxml2: jing, the reference implementation of RELAX NG, which shares no code with the libxml2 that lxml and
 * xmllint are builds of, and the W3C Nu HTML Checker, which checks conformance to HTML5. Each is downloaded once into {@code lib/} by its script, pinned to a
 * version and a checksum. Jing is part of the build: where it cannot be fetched the test fails, with the way to opt out ({@link Tool#missing}). The Nu HTML
 * Checker is a larger download and checks the HTML and not the structure, so it is opt-in: run it with {@code -Drule11.optional=true}.
 */
class StandardsValidatorsTest {

  /** What the download scripts end with when they cannot fetch or verify the program: a status of 2, or 127 if bash itself is not there. */
  private static boolean notFetched(Tool.Result r) { return r.exit() == 2 || r.exit() == Tool.NOT_FOUND; }

  @BeforeAll
  static void writeTheControls() throws IOException { new ControlDocuments().write(FixtureDocumentsTest.DIRECTORY); }

  @Test
  void jingAcceptsTheControlsAgainstTheGeneratedGrammar() {
    Tool.Result r = Tool.run(List.of("tools/jing_check.sh"));
    if (notFetched(r)) Tool.missing("jing (fetched by tools/jing_check.sh: needs bash, curl, sha256sum, java and the network once)", r.output().strip());
    assertEquals(0, r.exit(), r.output());
    assertTrue(r.output().contains("valid against spec/rule11-document.rng"), r.output());
  }

  @Test
  void theNuHtmlCheckerFindsNoErrorInTheControls() {
    assumeTrue(Boolean.getBoolean("rule11.optional"), "set -Drule11.optional=true to download and run the Nu HTML Checker");
    Tool.Result r = Tool.run(List.of("tools/vnu_check.sh"));
    if (notFetched(r)) Tool.missing("the Nu HTML Checker (fetched by tools/vnu_check.sh: needs bash, curl, sha512sum, tar, java and the network once)", r.output().strip());
    assertEquals(0, r.exit(), r.output());
    assertTrue(r.output().contains("0 error(s)"), r.output());
  }
}
