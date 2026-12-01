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

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.render.FileRelativeLinks;
import io.github.metavacua.rule11.verify.Tool;

/**
 * {@code tools/resolve_refs.py}: that the relative references of a document name files that exist, from the directory that the document is in. Needs {@code python3}
 * with lxml.
 */
class ResolveRefsScriptTest {

  private static final Path SCRIPT = Path.of("tools", "resolve_refs.py");

  @BeforeEach
  void pythonWithLxmlIsNeeded() { Tool.require(Tool.PYTHON); }

  /**
   * A document in {@code dir/generated} with a ref for each of the hrefs, and, beside that directory, {@code evidence/e.md} and the directory {@code sub}: so that
   * {@code ../evidence/e.md} names a file and {@code e.md} (which is what it would be from {@code evidence}) does not.
   */
  private static Path document(Path dir, String... hrefs) throws IOException {
    Files.createDirectories(dir.resolve("evidence"));
    Files.createDirectories(dir.resolve("sub"));
    Files.createDirectories(dir.resolve("generated/local"));
    Files.writeString(dir.resolve("evidence/e.md"), "evidence");
    Files.writeString(dir.resolve("generated/local/l.md"), "local");
    StringBuilder refs = new StringBuilder();
    for (String href : hrefs) refs.append("<ref href=\"").append(href.replace("&", "&amp;")).append("\">x</ref> ");
    return Files.writeString(dir.resolve("generated/doc.akn.xml"), "<akomaNtoso xmlns=\"" + AknSupport.AKN + "\"><doc name=\"d\"><mainBody><p>" + refs + "</p></mainBody></doc></akomaNtoso>");
  }

  @Test
  void relativeReferencesToFilesAndDirectoriesThatExistResolveFromTheDirectoryOfTheDocument(@TempDir Path dir) throws IOException {
    Path doc = document(dir, "../evidence/e.md", "../evidence/e.md#section", "../evidence/e.md?x=1", "../sub", "local/l.md", "./local/l.md", "../evidence/%65.md", "local/../../evidence/e.md");
    Tool.Result result = Tool.python(SCRIPT, doc);
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().contains(": all 8 relative references resolve from " + doc.getParent()), result.output());
  }

  @Test
  void aReferenceIsRelativeToTheFileAndNotToAnotherDirectory(@TempDir Path dir) throws IOException {
    Path doc = document(dir, "evidence/e.md", "sub");
    Tool.Result result = Tool.python(SCRIPT, doc);
    assertEquals(1, result.exit(), "from the directory of the document, evidence/e.md and sub are not there: " + result.output());
    assertTrue(result.output().contains(": 2 of 2 relative references do not resolve from " + doc.getParent()), result.output());
  }

  @Test
  void absoluteUrisPathsFromTheRootOfAServerAndFragmentsAreNotFilesAndAreNotChecked(@TempDir Path dir) throws IOException {
    Path doc = document(dir, "https://example.invalid/a", "http://example.invalid/b", "ni:///sha-256;abc", "mailto:a@example.invalid", "urn:isbn:1", "/ontology/person/akn/A", "#new-law", "local/l.md");
    Tool.Result result = Tool.python(SCRIPT, doc);
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().contains(": all 1 relative references resolve"), result.output());
  }

  @Test
  void aReferenceToAFileThatIsNotThereIsReportedAndIsExitStatus1(@TempDir Path dir) throws IOException {
    Path doc = document(dir, "../evidence/e.md", "../evidence/absent.md", "../../README.md", "../sub/absent/", "https://example.invalid/a");
    Tool.Result result = Tool.python(SCRIPT, doc);
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains(": 3 of 4 relative references do not resolve from " + doc.getParent()), result.output());
    assertTrue(result.output().contains("  - ../evidence/absent.md"), result.output());
    assertTrue(result.output().contains("  - ../../README.md"), result.output());
    assertTrue(result.output().contains("  - ../sub/absent/"), result.output());
    assertFalse(result.output().contains("  - ../evidence/e.md"), result.output());
  }

  /** A document in {@code dir/generated} whose metadata has one reference of each of the four kinds, with the href given for the reference to the matter, and whose text has no ref. */
  private static Path documentWithMetadata(Path dir, String matterHref) throws IOException {
    Files.createDirectories(dir.resolve("matter"));
    Files.createDirectories(dir.resolve("generated"));
    Files.writeString(dir.resolve("matter/README.md"), "the matter");
    return Files.writeString(dir.resolve("generated/doc.akn.xml"), "<akomaNtoso xmlns=\"" + AknSupport.AKN + "\"><doc name=\"d\"><meta><references source=\"#x\">"
        + "<TLCPerson eId=\"p\" href=\"/ontology/person/akn/Someone\" showAs=\"Someone\"/>"
        + "<TLCRole eId=\"r\" href=\"/ontology/role/akn/author\" showAs=\"Author\"/>"
        + "<TLCReference eId=\"matter\" name=\"matter\" href=\"" + matterHref + "\" showAs=\"The matter\"/>"
        + "<TLCConcept eId=\"c\" href=\"/ontology/concept/akn/Concept\" showAs=\"Concept\"/>"
        + "</references></meta><mainBody><p>text</p></mainBody></doc></akomaNtoso>");
  }

  @Test
  void theReferenceOfTheMetadataThatNamesTheMatterIsLookedAtAndTheOntologyReferencesAreNot(@TempDir Path dir) throws IOException {
    Tool.Result result = Tool.python(SCRIPT, documentWithMetadata(dir, "../matter/README.md"));
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().contains(": all 1 relative references resolve"), "the TLCReference is checked, and the TLCPerson, TLCRole and TLCConcept, whose hrefs begin with a slash and are not files, are not: " + result.output());
  }

  @Test
  void aReferenceOfTheMetadataThatNamesNoFileIsReportedAndIsExitStatus1(@TempDir Path dir) throws IOException {
    Tool.Result result = Tool.python(SCRIPT, documentWithMetadata(dir, "NOSUCHFILE.md"));
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains(": 1 of 1 relative references do not resolve"), result.output());
    assertTrue(result.output().contains("  - NOSUCHFILE.md"), result.output());
  }

  @Test
  void aReferenceOfTheMetadataThatIsRelativeToAnotherDirectoryThanTheFilesIsReported(@TempDir Path dir) throws IOException {
    Tool.Result result = Tool.python(SCRIPT, documentWithMetadata(dir, "README.md"));
    assertEquals(1, result.exit(), "README.md is in the matter's directory, and the file is not: " + result.output());
    assertTrue(result.output().contains("  - README.md"), result.output());
  }

  @Test
  void aReferenceOfTheMetadataThatIsAUriIsNotAFile(@TempDir Path dir) throws IOException {
    Tool.Result result = Tool.python(SCRIPT, documentWithMetadata(dir, "https://example.invalid/matter"));
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().contains(": all 0 relative references resolve"), result.output());
  }

  @Test
  void aDocumentWithNoReferencesResolvesTrivially(@TempDir Path dir) throws IOException {
    Tool.Result result = Tool.python(SCRIPT, document(dir));
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().contains(": all 0 relative references resolve"), result.output());
  }

  @Test
  void everyDocumentIsGivenItsOwnVerdictAndOneThatHasAReferenceThatDoesNotResolveFailsTheRun(@TempDir Path dir) throws IOException {
    Path good = document(dir, "../evidence/e.md");
    Path other = Files.createDirectories(dir.resolve("generated/local"));
    Path bad = Files.writeString(other.resolve("doc.akn.xml"), Files.readString(good));
    Tool.Result result = Tool.python(SCRIPT, good, bad);
    assertEquals(1, result.exit(), "the same reference is not there from the other directory: " + result.output());
    assertTrue(result.output().contains(good + ": all 1 relative references resolve"), result.output());
    assertTrue(result.output().contains(bad + ": 1 of 1 relative references do not resolve from " + other), result.output());
  }

  @Test
  void noDocumentAndADocumentThatCannotBeReadAreExitStatus2(@TempDir Path dir) throws IOException {
    assertEquals(2, Tool.python(SCRIPT).exit());
    assertEquals(2, Tool.python(SCRIPT, dir.resolve("absent.xml")).exit());
    assertEquals(2, Tool.python(SCRIPT, Files.writeString(dir.resolve("broken.xml"), "<a>")).exit());
  }

  // ------------------------------------------------------------------------------------------------ what the renderer writes

  /** A repository of a matter with the evidence that {@code AknPapers.evidenceInTheMatter()} links, and the directory that the renderer writes to; returns the rendered file. */
  private static Path rendered(Path repository) throws IOException {
    Path matter = Files.createDirectories(repository.resolve(AknSupport.MATTER_DIRECTORY));
    Files.createDirectories(matter.resolve("evidence"));
    Files.writeString(matter.resolve("evidence/fixture-findings.md"), "findings");
    Files.writeString(matter.resolve("README.md"), "the matter, which the metadata of the fixtures names");
    Path generated = Files.createDirectories(repository.resolve("rd/rule11-types/generated"));
    AknRenderer renderer = new AknRenderer(AknSupport.metaXml(), new AknOptions(java.util.Optional.of(new MetaReference("proponent")), new FileRelativeLinks(repository, generated), new FileRelativeLinks(matter, generated)));
    return Files.writeString(generated.resolve("rendered.akn.xml"), renderer.render(new Rule11Composer().compose(AknPapers.evidenceInTheMatter())));
  }

  @Test
  void theReferencesTheRendererWritesResolveFromTheFileItWritesAndABrokenOneIsCaught(@TempDir Path repository) throws IOException {
    Path rendered = rendered(repository);
    Tool.Result whole = Tool.python(SCRIPT, rendered);
    assertEquals(0, whole.exit(), whole.output());
    assertTrue(whole.output().contains(": all 3 relative references resolve from " + rendered.getParent()), "the two links to the evidence and the reference to the matter: " + whole.output());

    Files.delete(repository.resolve(AknSupport.MATTER_DIRECTORY + "evidence/fixture-findings.md"));
    Tool.Result evidence = Tool.python(SCRIPT, rendered);
    assertEquals(1, evidence.exit(), evidence.output());
    assertTrue(evidence.output().contains(": 2 of 3 relative references do not resolve"), evidence.output());
    assertTrue(evidence.output().contains("  - " + AknSupport.TO_MATTER + "evidence/fixture-findings.md"), evidence.output());

    Files.writeString(repository.resolve(AknSupport.MATTER_DIRECTORY + "evidence/fixture-findings.md"), "findings");
    Files.delete(repository.resolve(AknSupport.MATTER_DIRECTORY + "README.md"));
    Tool.Result matter = Tool.python(SCRIPT, rendered);
    assertEquals(1, matter.exit(), "the reference of the metadata to the matter is broken: " + matter.output());
    assertTrue(matter.output().contains(": 1 of 3 relative references do not resolve"), matter.output());
    assertTrue(matter.output().contains("  - " + AknSupport.TO_MATTER + "README.md"), matter.output());
  }
}
