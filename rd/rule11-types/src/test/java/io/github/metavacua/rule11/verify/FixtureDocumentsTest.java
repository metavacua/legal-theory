package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/**
 * Writes the control documents that the Python tools read: {@code Fixtures.everyKind()} unsigned and signed, {@code Fixtures.smallest()}, and three more
 * that cover what the fixtures do not (see {@link ControlDocuments}), as XHTML and as Markdown, into {@code target/fixture-documents}.
 */
class FixtureDocumentsTest {

  static final Path DIRECTORY = Path.of("target", "fixture-documents");

  private final ControlDocuments controls = new ControlDocuments();

  @Test
  void writesTheControlDocumentsAsXhtmlAndAsMarkdown() throws Exception {
    controls.write(DIRECTORY);
    List<String> expected = new ArrayList<>();
    for (String name : controls.names()) {
      expected.add(name + ".xhtml");
      expected.add(name + ".md");
    }
    List<String> written;
    try (var files = Files.list(DIRECTORY)) {
      written = files.map(p -> p.getFileName().toString()).sorted().toList();
    }
    assertEquals(expected.stream().sorted().toList(), written);
    for (String name : controls.names()) {
      assertTrue(Files.readString(DIRECTORY.resolve(name + ".md")).startsWith("# "), name + ".md starts with the title");
    }
  }

  @Test
  void eachXhtmlControlIsWellFormedAndNamesTheStateOfItsPaper() throws Exception {
    controls.write(DIRECTORY);
    for (ControlDocuments.Control c : controls.all()) {
      String xml = Files.readString(DIRECTORY.resolve(c.name() + ".xhtml"));
      DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
      f.setNamespaceAware(true);
      f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      org.w3c.dom.Document d = f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
      Element article = (Element) d.getElementsByTagNameNS("http://www.w3.org/1999/xhtml", "article").item(0);
      String expectedState = c.name().endsWith("-signed") ? "signed" : "unsigned";
      assertEquals(expectedState, article.getAttribute("data-state"), c.name());
    }
  }

  @Test
  void theControlsCoverEveryNodeTypeOfTheDocument() throws IOException {
    controls.write(DIRECTORY);
    StringBuilder all = new StringBuilder();
    for (String name : controls.names()) all.append(Files.readString(DIRECTORY.resolve(name + ".xhtml")));
    Structure structure = new StructureExporter().export(io.github.metavacua.rule11.document.paper.Document.class);
    List<String> uncovered = new ArrayList<>();
    for (Definition.NodeDef n : structure.nodes()) {
      if (!all.toString().contains("data-type=\"" + n.type().getSimpleName() + "\"")) uncovered.add(n.type().getSimpleName());
    }
    assertTrue(uncovered.isEmpty(), "node types that no control document contains, so that the oracles are not shown to accept them: " + uncovered);
  }
}
