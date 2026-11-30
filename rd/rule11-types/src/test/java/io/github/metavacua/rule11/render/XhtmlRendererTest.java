package io.github.metavacua.rule11.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.support.Fixtures;

class XhtmlRendererTest {

  private final Rule11Composer composer = new Rule11Composer();
  private final XhtmlRenderer xhtml = new XhtmlRenderer();

  private org.w3c.dom.Document parse(String xml) throws Exception {
    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
    f.setNamespaceAware(true);
    f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  void theOutputIsWellFormedXhtmlAndNamesTheStateOfThePaper() throws Exception {
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    Element unsigned = parse(xhtml.render(composer.compose(u))).getDocumentElement();
    assertEquals("html", unsigned.getLocalName());
    assertEquals("http://www.w3.org/1999/xhtml", unsigned.getNamespaceURI());
    Element article = (Element) unsigned.getElementsByTagNameNS("*", "article").item(0);
    assertEquals("unsigned", article.getAttribute("data-state"));
    Element signed = (Element) parse(xhtml.render(composer.compose(Fixtures.signed(u)))).getElementsByTagNameNS("*", "article").item(0);
    assertEquals("signed", signed.getAttribute("data-state"));
  }

  @Test
  void everyTextNodeOfTheDocumentIsInsideASpanThatNamesItsSource() throws Exception {
    org.w3c.dom.Document d = parse(xhtml.render(composer.compose(Fixtures.signed(Fixtures.everyKind()))));
    Element article = (Element) d.getElementsByTagNameNS("*", "article").item(0);
    checkText(article);
  }

  private void checkText(org.w3c.dom.Node n) {
    NodeList kids = n.getChildNodes();
    for (int i = 0; i < kids.getLength(); i++) {
      org.w3c.dom.Node k = kids.item(i);
      if (k.getNodeType() == org.w3c.dom.Node.TEXT_NODE) {
        if (!k.getTextContent().isBlank()) {
          Element parent = (Element) n;
          assertEquals("span", parent.getLocalName(), "text outside a span: " + k.getTextContent());
          assertTrue(parent.hasAttribute("class"), "a span with text names its source: " + k.getTextContent());
        } else {
          Element parent = (Element) n;
          boolean punctuationSpan = parent.getLocalName().equals("span") && parent.hasAttribute("class");
          assertTrue(punctuationSpan || !(parent.getLocalName().equals("p") || parent.getLocalName().equals("span") || parent.getLocalName().startsWith("h")),
              "white space was added inside inline content of " + parent.getLocalName());
        }
      } else if (k.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE) {
        checkText(k);
      }
    }
  }

  @Test
  void writesTheFixtureForReading() throws IOException {
    Path dir = Path.of("target", "test-output");
    Files.createDirectories(dir);
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    Files.writeString(dir.resolve("fixture-unsigned.xhtml"), xhtml.render(composer.compose(u)));
    Files.writeString(dir.resolve("fixture-signed.xhtml"), xhtml.render(composer.compose(Fixtures.signed(u))));
  }
}
