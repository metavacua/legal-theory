package io.github.metavacua.rule11.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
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
import org.w3c.dom.NodeList;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.support.Fixtures;

class XhtmlRendererTest {

  private static final String XHTML = "http://www.w3.org/1999/xhtml";

  private final Rule11Composer composer = new Rule11Composer();
  private final XhtmlRenderer xhtml = new XhtmlRenderer(LinkPolicy.AS_GIVEN);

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
    assertEquals(XHTML, unsigned.getNamespaceURI());
    Element article = (Element) unsigned.getElementsByTagNameNS("*", "article").item(0);
    assertEquals("unsigned", article.getAttribute("data-state"));
    Element signed = (Element) parse(xhtml.render(composer.compose(Fixtures.signed(u)))).getElementsByTagNameNS("*", "article").item(0);
    assertEquals("signed", signed.getAttribute("data-state"));
  }

  @Test
  void theFileIsXmlInUtf8WithTheNamespaceDeclaredOnTheRootAndNowhereElseAndEveryElementIsClosed() throws Exception {
    String xml = xhtml.render(composer.compose(Fixtures.everyKind()));
    assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?><html xmlns=\"" + XHTML + "\" "), xml.substring(0, 120));
    assertEquals(1, xml.split("xmlns", -1).length - 1);
    assertTrue(xml.contains("<meta charset=\"utf-8\"/>"), "the JDK writes a document whose root is named html as HTML unless it is told that this is XML, and then <meta> is not closed");
    assertEquals("xhtml", xhtml.extension());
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
  void theBlocksAreOnLinesOfTheirOwnIndentedByTwoSpacesAndNoInlineElementIsBrokenOrIndented() throws Exception {
    String xml = xhtml.render(composer.compose(Fixtures.signed(Fixtures.smallest())));
    List<String> lines = xml.lines().toList();
    assertTrue(lines.get(0).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?><html "), lines.get(0));
    assertEquals("  <head>", lines.get(1));
    assertEquals("    <meta charset=\"utf-8\"/>", lines.get(2));
    assertTrue(lines.contains("  </head>") && lines.contains("  <body>") && lines.contains("  </body>"), xml);
    assertTrue(lines.stream().anyMatch(l -> l.matches("    <article [^>]*>")), "the article is one level inside the body: " + xml);
    assertEquals("</html>", lines.get(lines.size() - 1));
    for (String line : lines) {
      String tag = line.stripLeading();
      if (tag.startsWith("<p ") || tag.matches("<h[1-5]>.*")) assertTrue(tag.matches("<(p|h[1-5])\\b.*</(p|h[1-5])>"), "a sentence or a heading is on one line: " + line);
    }
    assertEquals(lines.stream().filter(l -> l.stripLeading().startsWith("<section")).count(), lines.stream().filter(l -> l.stripLeading().equals("</section>")).count(),
        "every section starts on a line of its own and ends on one");
  }

  @Test
  void theMeansOfDerivationIsASentenceOfItsOwnTypeWhoseTextKeepsItsNewLinesAndWhoseStyleKeepsThemOnTheScreen() throws Exception {
    org.w3c.dom.Document d = parse(xhtml.render(composer.compose(Fixtures.everyKind())));
    List<String> derivations = new ArrayList<>();
    NodeList paragraphs = d.getElementsByTagNameNS(XHTML, "p");
    for (int i = 0; i < paragraphs.getLength(); i++) {
      Element p = (Element) paragraphs.item(i);
      if (p.getAttribute("data-type").equals("DerivationSentence")) {
        derivations.add(p.getTextContent());
        Element clause = (Element) p.getFirstChild();
        assertEquals("clause", clause.getAttribute("data-level"));
        assertEquals(1, clause.getChildNodes().getLength());
        Element span = (Element) clause.getFirstChild();
        assertEquals("content", span.getAttribute("class"));
        assertTrue(span.getAttribute("data-origin").matches("FX-[FD]1/derivation/EV-FX[12]"), span.getAttribute("data-origin"));
      }
    }
    assertEquals(List.of("Queries:\nSELECT count(*) FROM fixture_table;\nSELECT * FROM fixture_table WHERE fixture = 'a `quoted` word';", "Query: SELECT 1 AS fixture;"), derivations);
    String style = d.getElementsByTagNameNS(XHTML, "style").item(0).getTextContent();
    assertTrue(style.contains("p[data-type='DerivationSentence']{white-space:pre-wrap;"), style);
  }

  /** The {@code data-link} of every span that has one, in document order. */
  private static List<String> dataLinks(org.w3c.dom.Document d) {
    NodeList spans = d.getElementsByTagNameNS(XHTML, "span");
    List<String> links = new ArrayList<>();
    for (int i = 0; i < spans.getLength(); i++) if (((Element) spans.item(i)).hasAttribute("data-link")) links.add(((Element) spans.item(i)).getAttribute("data-link"));
    return links;
  }

  @Test
  void theLinkOfADatumIsWrittenInDataLinkAsTheLinkPolicyGivesIt() throws Exception {
    List<String> asGiven = dataLinks(parse(xhtml.render(composer.compose(Fixtures.everyKind()))));
    assertEquals(List.of("https://example.invalid/fixture-v-fixture", "https://example.invalid/page", "https://example.invalid/excerpts",
        "docs/court-record/matters/platform-tos-constitutional-limits/evidence/fixture.md", "https://example.invalid/page"), asGiven,
        "with LinkPolicy.AS_GIVEN the links are the ones that the data has, in document order");
    List<String> moved = dataLinks(parse(new XhtmlRenderer(link -> URI.create("../" + link)).render(composer.compose(Fixtures.everyKind()))));
    assertEquals(asGiven.stream().map(link -> "../" + link).toList(), moved, "the policy is applied to every link, and to nothing else");
  }

  @Test
  void aRendererIsMadeWithALinkPolicy() {
    assertThrows(NullPointerException.class, () -> new XhtmlRenderer(null));
  }

  @Test
  void writesTheFixtureForReading() throws IOException {
    Path dir = Path.of("target", "test-output");
    Files.createDirectories(dir);
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    Files.writeString(dir.resolve("fixture-unsigned.xhtml"), xhtml.render(composer.compose(u)));
    Files.writeString(dir.resolve("fixture-signed.xhtml"), xhtml.render(composer.compose(Fixtures.signed(u))));
  }

  // ------------------------------------------------------------------------------------------------ what the JDK's DOM and Transformer do with the text

  private static List<Element> children(Element parent, String local) {
    List<Element> out = new ArrayList<>();
    for (org.w3c.dom.Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element e && local.equals(e.getLocalName())) out.add(e);
    return out;
  }

  /** The text of the span with the origin, which must be there exactly once. */
  private static String spanOf(org.w3c.dom.Document d, String origin) {
    List<String> found = new ArrayList<>();
    NodeList spans = d.getElementsByTagNameNS(XHTML, "span");
    for (int i = 0; i < spans.getLength(); i++) if (origin.equals(((Element) spans.item(i)).getAttribute("data-origin"))) found.add(spans.item(i).getTextContent());
    assertEquals(1, found.size(), origin);
    return found.get(0);
  }

  /** What a signature binds, as {@code spec/xhtml-format.md} defines it, read from the parsed file and not from the document that the file was made from. */
  private static String signedContentOf(org.w3c.dom.Document d) {
    StringBuilder out = new StringBuilder();
    Element article = (Element) d.getElementsByTagNameNS(XHTML, "article").item(0);
    for (Element section : children(article, "section")) {
      if (section.getAttribute("data-id").equals("identity") || section.getAttribute("data-id").equals("b")) appendContent(section, out);
    }
    return out.toString();
  }

  private static void appendContent(Element node, StringBuilder out) {
    for (org.w3c.dom.Node n = node.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && e.getLocalName().matches("h[1-5]")) out.append(e.getTextContent()).append('\n');
    }
    for (Element p : children(node, "p")) out.append(p.getTextContent()).append('\n');
    for (Element section : children(node, "section")) appendContent(section, out);
  }

  @Test
  void aCarriageReturnALineFeedAndATabInTextAreReadBackUnchanged() throws Exception {
    String purpose = "line one\r\nline two\tend\rlast\n";
    String xml = xhtml.render(composer.compose(Fixtures.withPurpose(purpose)));
    assertTrue(xml.contains("line one&#13;\nline two"), "the carriage return is a character reference, for a parser would read a raw one as a line feed: " + xml);
    assertEquals(purpose, spanOf(parse(xml), "FX0/purpose"));
  }

  @Test
  void aLineBreakOrATabIsNotInTheLinkOfADatumSoNoAttributeOfADocumentHoldsOne() {
    // a link is a URI, which refuses them (they are written %0D, %0A and %09); that the writer keeps them exactly in an attribute value is tested by DomWriterTest
    for (String source : List.of("https://example.invalid/a\r\nb", "https://example.invalid/a\tb", "https://example.invalid/a b")) {
      assertThrows(IllegalArgumentException.class, () -> Fixtures.withEvidenceAt(source), source);
    }
  }

  @Test
  void theDigestThatASignatureBindsIsTheDigestOfTheTextOfTheParsedFileWhateverTheTextHolds() throws Exception {
    for (String purpose : List.of("line one\r\nline two", "tab\tseparated", "a\rb", "<b>&amp;</b> \"x\" 'y' ]]>", "café 😀 —", "  padded  ")) {
      var document = composer.compose(Fixtures.signed(Fixtures.withPurpose(purpose)));
      org.w3c.dom.Document parsed = parse(xhtml.render(document));
      assertEquals(document.signedContent(), signedContentOf(parsed), "the text that the file holds is the text that was signed: " + purpose);
      assertEquals(document.contentDigest(), Sha256.of(signedContentOf(parsed)), purpose);
      assertEquals("sha256:" + document.contentDigest().hex(), spanOf(parsed, "FX0/signature/digest"), "and the digest in the signed sentence is the digest of that text");
    }
  }

  @Test
  void theCharactersThatXmlEscapesAreWrittenAsEntitiesAndReadBackUnchanged() throws Exception {
    String purpose = "a<b & c>d \"double\" and 'single' ]]> end";
    String source = "https://example.invalid/search?a=1&b='2'&c=3";
    String text = xhtml.render(composer.compose(Fixtures.withPurpose(purpose)));
    assertTrue(text.contains("a&lt;b &amp; c&gt;d \"double\" and 'single' ]]&gt; end"), text);
    assertFalse(text.contains("a<b"), "no markup of the text is left to be read as markup");
    assertEquals(purpose, spanOf(parse(text), "FX0/purpose"));
    String attribute = xhtml.render(composer.compose(Fixtures.withEvidenceAt(source)));
    assertTrue(attribute.contains("search?a=1&amp;b='2'&amp;c=3"), "an ampersand of an attribute is an entity: " + attribute);
    NodeList spans = parse(attribute).getElementsByTagNameNS(XHTML, "span");
    List<String> links = new ArrayList<>();
    for (int i = 0; i < spans.getLength(); i++) if (((Element) spans.item(i)).hasAttribute("data-link")) links.add(((Element) spans.item(i)).getAttribute("data-link"));
    assertEquals(List.of(source), links);
  }
}
