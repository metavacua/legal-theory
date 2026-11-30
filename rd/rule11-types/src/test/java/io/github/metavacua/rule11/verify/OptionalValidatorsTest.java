package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Two more validators, which are not libxml2 and are not ours: jing, the reference implementation of RELAX NG, and the W3C Nu HTML Checker, which checks
 * conformance to HTML5. Each is downloaded once into {@code lib/} by its script, so these tests are opt-in: run them with {@code -Drule11.optional=true}.
 * Without the property they are skipped, and the build needs no network.
 */
class OptionalValidatorsTest {

  private final Tool tool = new Tool();

  @BeforeAll
  static void writeTheControls() throws IOException { new ControlDocuments().write(FixtureDocumentsTest.DIRECTORY); }

  private void optIn() {
    assumeTrue(Boolean.getBoolean("rule11.optional"), "set -Drule11.optional=true to download and run jing and the Nu HTML Checker");
    assumeTrue(tool.works("bash", "-c", "command -v curl && command -v java && command -v sha256sum && command -v sha512sum && command -v tar"), "bash, curl, java, sha256sum, sha512sum and tar are needed");
  }

  @Test
  void jingAcceptsTheControlsAgainstTheGeneratedGrammar() throws Exception {
    optIn();
    Tool.Result r = tool.run(List.of("tools/jing_check.sh"));
    assertEquals(0, r.exit(), r.output());
    assertTrue(r.output().contains("valid against spec/rule11-document.rng"), r.output());
  }

  @Test
  void theNuHtmlCheckerFindsNoErrorInTheControls() throws Exception {
    optIn();
    Tool.Result r = tool.run(List.of("tools/vnu_check.sh"));
    assertEquals(0, r.exit(), r.output());
    assertTrue(r.output().contains("0 error(s)"), r.output());
  }
}
