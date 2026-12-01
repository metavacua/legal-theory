package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.support.Fixtures;
import io.github.metavacua.rule11.verify.ControlDocuments;

class AknOutputTest {

  /**
   * The six control documents of the verification, as Akoma Ntoso, in {@code target/fixture-documents-akn}: the same controls that {@code ControlDocuments} writes as XHTML and
   * Markdown into {@code target/fixture-documents} (the directory that holds exactly those files), with the same names. {@code run.sh} copies them to {@code generated/fixtures}, and checks
   * each by the schema in two implementations and by the Schematron on two engines, so that the state of a paper in Akoma Ntoso, unsigned and signed, is shown and checked.
   */
  @Test
  void writesTheControlDocumentsAsAkomaNtosoForTheChecksOfRunSh() throws IOException {
    Path dir = Path.of("target", "fixture-documents-akn");
    Files.createDirectories(dir);
    AknRenderer akn = AknSupport.renderer(AknSupport.GENERATED.resolve("fixtures"));   // where run.sh puts them: their links are relative to that directory
    ControlDocuments controls = new ControlDocuments();
    for (ControlDocuments.Control control : controls.all()) Files.writeString(dir.resolve(control.name() + ".akn.xml"), akn.render(control.document()));
    try (var files = Files.list(dir)) {
      assertEquals(controls.names().stream().map(name -> name + ".akn.xml").sorted().toList(), files.map(f -> f.getFileName().toString()).sorted().toList());
    }
    assertEquals(6, controls.names().size());
  }

  /** The fixtures as Akoma Ntoso files in {@code target/test-output}, for a reader and for the tools that check a file (xmllint, the Python scripts). */
  @Test
  void writesTheFixturesForReading() throws IOException {
    Path dir = Path.of("target", "test-output");
    Files.createDirectories(dir);
    Rule11Composer composer = new Rule11Composer();
    AknRenderer akn = AknSupport.renderer();
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    Files.writeString(dir.resolve("fixture-unsigned.akn.xml"), akn.render(composer.compose(u)));
    Files.writeString(dir.resolve("fixture-signed.akn.xml"), akn.render(composer.compose(Fixtures.signed(u))));
    Files.writeString(dir.resolve("smallest.akn.xml"), akn.render(composer.compose(Fixtures.smallest())));
    Files.writeString(dir.resolve("certification-shape.akn.xml"), akn.render(composer.compose(AknPapers.certificationShape())));
    for (String name : List.of("fixture-unsigned", "fixture-signed", "smallest", "certification-shape")) {
      assertTrue(Files.readString(dir.resolve(name + ".akn.xml")).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?><akomaNtoso xmlns="), name);
    }
  }
}
