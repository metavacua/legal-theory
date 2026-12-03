package io.github.metavacua.rule11.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** {@link DomWriter}: what the two XML renderers share, tried on small documents of its own. */
class DomWriterTest {

  private static final String NS = "urn:example:ns";

  private final DomWriter writer = new DomWriter();

  private static Element add(Element parent, String name) {
    Element child = parent.getOwnerDocument().createElementNS(NS, name);
    parent.appendChild(child);
    return child;
  }

  private Document newDocument(String rootName) {
    Document dom = writer.newDocument();
    dom.appendChild(dom.createElementNS(NS, rootName));
    return dom;
  }

  private String write(Document dom, Set<String> inline) throws IOException {
    StringBuilder out = new StringBuilder();
    writer.write(dom, inline, out);
    return out.toString();
  }

  private static Document parse(String xml) throws Exception {
    return DocumentBuilderFactory.newNSInstance().newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  void anElementIsMadeInTheNamespaceOfTheCallerAsTheLastChildOfItsParentWithTheAttributesGivenInTurn() {
    Document dom = newDocument("root");
    Element first = DomWriter.element(dom.getDocumentElement(), NS, "first");
    Element second = DomWriter.element(dom.getDocumentElement(), NS, "second", "b", "2", "a", "1");
    Element nested = DomWriter.element(second, "urn:example:other", "nested", "x", "a & \"b\"");
    assertEquals(List.of(first, second), List.of(dom.getDocumentElement().getFirstChild(), dom.getDocumentElement().getLastChild()));
    assertEquals(NS, second.getNamespaceURI());
    assertEquals("urn:example:other", nested.getNamespaceURI());
    assertEquals("2", second.getAttribute("b"));
    assertEquals("1", second.getAttribute("a"));
    assertEquals(null, second.getAttributeNode("a").getNamespaceURI(), "an attribute is in no namespace");
    assertEquals(second, nested.getParentNode());
    assertEquals(0, first.getAttributes().getLength());
    assertEquals("a & \"b\"", nested.getAttribute("x"));
  }

  @Test
  void anElementWithAnAttributeThatHasNoValueIsRefused() {
    Document dom = newDocument("root");
    assertThrows(IllegalArgumentException.class, () -> DomWriter.element(dom.getDocumentElement(), NS, "x", "name"));
    assertEquals(0, dom.getDocumentElement().getChildNodes().getLength(), "nothing is added to the parent");
  }

  @Test
  void aNewDocumentIsEmptyAndNamespaceAware() {
    Document dom = writer.newDocument();
    assertEquals(null, dom.getDocumentElement());
    Element e = dom.createElementNS(NS, "x:name");
    assertEquals("name", e.getLocalName());
    assertEquals(NS, e.getNamespaceURI());
    assertEquals("x", e.getPrefix());
  }

  @Test
  void theDeclarationIsXml10InUtf8WithoutAStandaloneAndTheDefaultNamespaceIsDeclaredOnTheRootAndOnlyThere() throws Exception {
    Document dom = newDocument("root");
    add(add(dom.getDocumentElement(), "a"), "b").setTextContent("t");
    String xml = write(dom, Set.of());
    assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?><root xmlns=\"" + NS + "\">"), xml);
    assertEquals(1, xml.split("xmlns", -1).length - 1, xml);
    assertEquals("t", parse(xml).getElementsByTagNameNS(NS, "b").item(0).getTextContent());
  }

  /** The JDK's transform takes a document whose root is named html for HTML, unless it is told that this is XML: no declaration, {@code <meta>} unclosed, an entity for an accent. */
  @Test
  void aDocumentWhoseRootIsNamedHtmlIsWrittenAsXmlAndNotAsHtml() throws Exception {
    for (String namespace : Arrays.asList("http://www.w3.org/1999/xhtml", null)) {
      Document dom = writer.newDocument();
      Element html = dom.createElementNS(namespace, "html");
      dom.appendChild(html);
      Element head = dom.createElementNS(namespace, "head");
      html.appendChild(head);
      Element meta = dom.createElementNS(namespace, "meta");
      meta.setAttributeNS(null, "charset", "utf-8");
      head.appendChild(meta);
      Element title = dom.createElementNS(namespace, "title");
      title.setTextContent("café");
      head.appendChild(title);
      String xml = write(dom, Set.of());
      assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?><html"), "an HTML document has no declaration: " + xml);
      assertTrue(xml.contains("<meta charset=\"utf-8\"/>"), "an HTML document has <meta> unclosed, and is not XML: " + xml);
      assertTrue(xml.contains("<title>café</title>"), "an HTML document has &eacute;: " + xml);
      assertEquals(namespace, parse(xml).getDocumentElement().getNamespaceURI());
    }
  }

  @Test
  void anElementThatHoldsOnlyElementsHasItsChildrenOnLinesOfTheirOwnIndentedByTwoSpacesPerLevel() throws Exception {
    Document dom = newDocument("root");
    Element section = add(dom.getDocumentElement(), "section");
    add(section, "h1").setTextContent("Title");
    Element p = add(section, "p");
    add(p, "span").setTextContent("one");
    add(p, "span").setTextContent("two");
    add(section, "empty");
    assertEquals("<?xml version=\"1.0\" encoding=\"UTF-8\"?><root xmlns=\"" + NS + "\">\n"
        + "  <section>\n"
        + "    <h1>Title</h1>\n"
        + "    <p><span>one</span><span>two</span></p>\n"
        + "    <empty/>\n"
        + "  </section>\n"
        + "</root>", write(dom, Set.of("p")));
  }

  @Test
  void anElementThatIsNamedInlineHoldsItsContentExactlyHoweverDeepAndAnElementWithTextIsNeverLaidOut() throws Exception {
    Document dom = newDocument("root");
    Element inline = add(dom.getDocumentElement(), "line");
    add(add(inline, "a"), "b").setTextContent("x");
    Element mixed = add(dom.getDocumentElement(), "mixed");
    mixed.appendChild(dom.createTextNode("text "));
    add(add(mixed, "c"), "d").setTextContent("y");
    String xml = write(dom, Set.of("line"));
    assertTrue(xml.contains("\n  <line><a><b>x</b></a></line>\n"), xml);
    assertTrue(xml.contains("\n  <mixed>text <c><d>y</d></c></mixed>\n"), "white space inside an element that has text is part of its text: " + xml);
  }

  @Test
  void textAndAttributeValuesAreWrittenExactlyAndReadBackUnchanged() throws Exception {
    String text = "line one\r\nline two\tend\rlast\n <b>&amp;</b> \"x\" 'y' ]]> café — 😀 𐀀 􏿿";
    Document dom = newDocument("root");
    Element e = add(dom.getDocumentElement(), "e");
    e.setTextContent(text);
    e.setAttributeNS(null, "a", text);
    String xml = write(dom, Set.of("e"));
    assertTrue(xml.contains("one&#13;\nline two\tend&#13;last\n &lt;b&gt;&amp;amp;&lt;/b&gt;"), "a carriage return is a character reference, a line feed and a tab are not in text: " + xml);
    assertTrue(xml.contains("a=\"line one&#13;&#10;line two&#9;end&#13;last&#10; &lt;b&gt;"), "and in an attribute value all three are: " + xml);
    Element back = (Element) parse(xml).getElementsByTagNameNS(NS, "e").item(0);
    assertEquals(text, back.getTextContent());
    assertEquals(text, back.getAttribute("a"));
  }

  @Test
  void aCharacterThatXmlForbidsIsRefusedWithTheMessageOfTheDomAndNothingIsWritten() {
    for (String bad : List.of("a\u0001b", "a\u0000b", "a￾b", "a￿b", "a\uD800b", "a\uDC00", "a\uD83D")) {
      Document inText = newDocument("root");
      inText.getDocumentElement().setTextContent(bad);
      Document inAttribute = newDocument("root");
      inAttribute.getDocumentElement().setAttributeNS(null, "a", bad);
      for (Document dom : List.of(inText, inAttribute)) {
        StringBuilder out = new StringBuilder();
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> writer.write(dom, Set.of(), out), bad);
        assertTrue(e.getMessage().startsWith("InvalidXMLCharInDOM: "), e.getMessage());
        assertEquals("", out.toString());
      }
    }
  }

  @Test
  void anAttributeMadeWithTheMethodThatIsNotNamespaceAwareIsRefusedByTheDomSoARendererMakesItsWithSetAttributeNS() {
    Document dom = newDocument("root");
    dom.getDocumentElement().setAttribute("a", "b");
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> writer.write(dom, Set.of(), new StringBuilder()));
    assertTrue(e.getMessage().startsWith("NullLocalAttrName"), e.getMessage());
  }

  @Test
  void adjacentTextNodesAreOneTextAfterTheWriteAndTheTextIsTheirConcatenation() throws Exception {
    Document dom = newDocument("root");
    Element p = add(dom.getDocumentElement(), "p");
    for (String piece : List.of("one", " ", "two", "\r\n", "three")) p.appendChild(dom.createTextNode(piece));
    assertEquals(5, p.getChildNodes().getLength());
    String xml = write(dom, Set.of("p"));
    assertEquals(1, p.getChildNodes().getLength());
    assertTrue(xml.contains("<p>one two&#13;\nthree</p>"), xml);
    assertEquals("one two\r\nthree", parse(xml).getElementsByTagNameNS(NS, "p").item(0).getTextContent());
  }

  @Test
  void writingTheSameDocumentAgainGivesTheSameText() throws Exception {
    Document dom = newDocument("root");
    Element section = add(dom.getDocumentElement(), "section");
    add(section, "p").setTextContent("t");
    String first = write(dom, Set.of("p"));
    assertEquals(first, write(dom, Set.of("p")));
    assertFalse(first.contains("\n\n"), first);
  }
}
