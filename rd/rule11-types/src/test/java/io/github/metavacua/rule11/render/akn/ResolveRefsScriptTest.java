package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.verify.Tool;

/** {@code tools/resolve_refs.py}: that the relative references of a document name files that exist. Needs {@code python3} with lxml. */
class ResolveRefsScriptTest {

  private static final Path SCRIPT = Path.of("tools", "resolve_refs.py");

  @BeforeEach
  void pythonWithLxmlIsNeeded() { Tool.require(Tool.PYTHON); }

  /** A document with a ref for each of the hrefs, and a directory that holds {@code evidence/e.md} and the directory {@code sub}. */
  private static Path document(Path dir, String... hrefs) throws IOException {
    Files.createDirectories(dir.resolve("matter/evidence"));
    Files.createDirectories(dir.resolve("matter/sub"));
    Files.writeString(dir.resolve("matter/evidence/e.md"), "evidence");
    StringBuilder refs = new StringBuilder();
    for (String href : hrefs) refs.append("<ref href=\"").append(href.replace("&", "&amp;")).append("\">x</ref> ");
    return Files.writeString(dir.resolve("doc.akn.xml"), "<akomaNtoso xmlns=\"" + AknSupport.AKN + "\"><doc name=\"d\"><mainBody><p>" + refs + "</p></mainBody></doc></akomaNtoso>");
  }

  @Test
  void relativeReferencesToFilesAndDirectoriesThatExistResolve(@TempDir Path dir) throws IOException {
    Path doc = document(dir, "evidence/e.md", "evidence/e.md#section", "evidence/e.md?x=1", "sub", "../matter/evidence/e.md", "evidence/%65.md");
    Tool.Result result = Tool.python(SCRIPT, doc, dir.resolve("matter"));
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().startsWith("all 6 relative references resolve"), result.output());
  }

  @Test
  void absoluteUrisAndFragmentsAreNotFilesAndAreNotChecked(@TempDir Path dir) throws IOException {
    Path doc = document(dir, "https://example.invalid/a", "http://example.invalid/b", "ni:///sha-256;abc", "mailto:a@example.invalid", "urn:isbn:1", "#new-law", "evidence/e.md");
    Tool.Result result = Tool.python(SCRIPT, doc, dir.resolve("matter"));
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().startsWith("all 1 relative references resolve"), result.output());
  }

  @Test
  void aReferenceToAFileThatIsNotThereIsReportedAndIsExitStatus1(@TempDir Path dir) throws IOException {
    Path doc = document(dir, "evidence/e.md", "evidence/absent.md", "../../README.md", "sub/absent/", "https://example.invalid/a");
    Tool.Result result = Tool.python(SCRIPT, doc, dir.resolve("matter"));
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().startsWith("3 of 4 relative references do not resolve"), result.output());
    assertTrue(result.output().contains("  - evidence/absent.md"), result.output());
    assertTrue(result.output().contains("  - ../../README.md"), result.output());
    assertTrue(result.output().contains("  - sub/absent/"), result.output());
    assertFalse(result.output().contains("  - evidence/e.md"), result.output());
  }

  @Test
  void aDocumentWithNoReferencesResolvesTrivially(@TempDir Path dir) throws IOException {
    Tool.Result result = Tool.python(SCRIPT, document(dir), dir.resolve("matter"));
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().startsWith("all 0 relative references resolve"), result.output());
  }

  @Test
  void aWrongNumberOfArgumentsAndADocumentThatCannotBeReadAreExitStatus2(@TempDir Path dir) throws IOException {
    assertEquals(2, Tool.python(SCRIPT).exit());
    assertEquals(2, Tool.python(SCRIPT, document(dir)).exit());
    assertEquals(2, Tool.python(SCRIPT, dir.resolve("absent.xml"), dir).exit());
    assertEquals(2, Tool.python(SCRIPT, Files.writeString(dir.resolve("broken.xml"), "<a>"), dir).exit());
  }

  @Test
  void theReferencesTheRendererWritesForTheMattersEvidenceResolveFromTheMattersDirectory(@TempDir Path dir) throws IOException {
    Path matter = Files.createDirectories(dir.resolve("matter/evidence"));
    Files.writeString(matter.resolve("fixture-findings.md"), "findings");
    Path rendered = Files.writeString(dir.resolve("rendered.akn.xml"),
        AknSupport.renderer().render(new io.github.metavacua.rule11.compose.Rule11Composer().compose(AknPapers.evidenceInTheMatter())));
    Tool.Result result = Tool.python(SCRIPT, rendered, dir.resolve("matter"));
    assertEquals(1, result.exit(), "the evidence of the paper that is elsewhere in the repository does not resolve from the matter's directory: " + result.output());
    assertTrue(result.output().startsWith("1 of 2 relative references do not resolve"), result.output());
    assertTrue(result.output().contains("  - docs/other/fixture.md"), result.output());
  }
}
