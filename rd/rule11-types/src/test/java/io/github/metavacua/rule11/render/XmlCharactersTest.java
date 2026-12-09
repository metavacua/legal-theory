package io.github.metavacua.rule11.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.render.akn.AknOptions;
import io.github.metavacua.rule11.render.akn.AknRenderer;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The characters that XML 1.0 allows (production Char: tab, line feed, carriage return, U+0020 to U+D7FF, U+E000 to U+FFFD, and U+10000 to U+10FFFF), at and
 * around every boundary of the production. The model keeps any text; the XML renderers refuse a character that XML forbids, when they write, with the message
 * of the JDK's DOM, which checks it; the Markdown renderer writes any text; and a character that XML allows is read back from the file exactly as it was written.
 */
class XmlCharactersTest {

  private static final String AKN = "http://docs.oasis-open.org/legaldocml/ns/akn/3.0";

  private final Rule11Composer composer = new Rule11Composer();
  private final XhtmlRenderer xhtml = new XhtmlRenderer(LinkPolicy.AS_GIVEN);
  private final AknRenderer akn = new AknRenderer("<meta xmlns=\"" + AKN + "\"/>", new AknOptions(link -> link));

  /** A text, and a name that says what is in it, for the reader of a report. */
  private record Text(String name, String text) {
    @Override public String toString() { return name; }
  }

  static Stream<Text> allowed() {
    return Stream.of(new Text("tab", "\t"), new Text("line feed", "\n"), new Text("carriage return", "\r"), new Text("carriage return, line feed", "\r\n"),
        new Text("U+0020", " "), new Text("U+007F", "\u007F"), new Text("U+0085", "\u0085"), new Text("U+00A0", " "), new Text("U+00E9", "é"),
        new Text("U+2014", "—"), new Text("U+D7FF, the last before the surrogates", "퟿"), new Text("U+E000, the first after them", ""),
        new Text("U+FFFD", "�"), new Text("U+10000, the first beyond the BMP", "𐀀"), new Text("U+1F600", "😀"),
        new Text("U+10FFFF, the last", "􏿿"));
  }

  static Stream<Text> forbidden() {
    return Stream.of(new Text("U+0000", "\u0000"), new Text("U+0001", "\u0001"), new Text("U+0008, before the tab", "\u0008"), new Text("U+000B", "\u000B"),
        new Text("U+000C", "\u000C"), new Text("U+000E, after the carriage return", "\u000E"), new Text("U+001F, before the space", "\u001F"),
        new Text("U+FFFE", "￾"), new Text("U+FFFF", "￿"), new Text("a high surrogate alone", "\uD800"), new Text("the last high surrogate alone", "\uDBFF"),
        new Text("a low surrogate alone", "\uDC00"), new Text("the last low surrogate alone", "\uDFFF"), new Text("a high surrogate at the end", "a\uD83D"),
        new Text("a low surrogate before a high one", "\uDE00\uD83D"));
  }

  /** Whether a URI can hold the text in its path: it cannot hold a control character or a space, which a link writes as %XX; it holds the rest, those that XML forbids among them. */
  private static boolean aLinkHolds(Text text) {
    try {
      URI.create("https://example.invalid/" + text.text() + "/page");
      return true;
    } catch (IllegalArgumentException refused) {
      return false;
    }
  }

  static Stream<Text> forbiddenAndInALink() { return forbidden().filter(XmlCharactersTest::aLinkHolds); }

  static Stream<Text> forbiddenAndNotInALink() { return forbidden().filter(t -> !aLinkHolds(t)); }

  static Stream<Text> allowedAndInALink() { return allowed().filter(XmlCharactersTest::aLinkHolds); }

  static Stream<Text> allowedAndNotInALink() { return allowed().filter(t -> !aLinkHolds(t)); }

  private static org.w3c.dom.Document parse(String xml) throws Exception {
    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
    f.setNamespaceAware(true);
    f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  /** The text of the elements of the namespace with the local name, in order. */
  private static List<String> texts(org.w3c.dom.Document d, String namespace, String local) {
    List<String> out = new ArrayList<>();
    NodeList found = d.getElementsByTagNameNS(namespace, local);
    for (int i = 0; i < found.getLength(); i++) out.add(found.item(i).getTextContent());
    return out;
  }

  private static List<String> attributes(org.w3c.dom.Document d, String name) {
    List<String> out = new ArrayList<>();
    NodeList all = d.getElementsByTagNameNS("*", "*");
    for (int i = 0; i < all.getLength(); i++) if (((Element) all.item(i)).hasAttribute(name)) out.add(((Element) all.item(i)).getAttribute(name));
    return out;
  }

  // ------------------------------------------------------------------------------------------------ what XML forbids

  @ParameterizedTest
  @MethodSource("forbidden")
  void aCharacterThatXmlForbidsInTheTextOfADocumentIsRefusedByTheXhtmlAndTheAkomaNtosoRenderersWithTheMessageOfTheDom(Text forbidden) {
    var document = composer.compose(Fixtures.withPurpose("The purpose " + forbidden.text() + " of the paper."));
    for (Renderer renderer : List.of(xhtml, akn)) {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> renderer.render(document), renderer.getClass().getSimpleName());
      assertTrue(e.getMessage().contains("InvalidXMLCharInDOM"), e.getMessage());
    }
  }

  @ParameterizedTest
  @MethodSource("forbiddenAndNotInALink")
  void aCharacterThatXmlForbidsAndALinkCannotHoldIsRefusedByTheLinkSoNoAttributeCanHoldIt(Text forbidden) {
    assertThrows(IllegalArgumentException.class, () -> Fixtures.withEvidenceAt("https://example.invalid/" + forbidden.text() + "/page"));
  }

  @ParameterizedTest
  @MethodSource("forbiddenAndInALink")
  void aCharacterThatXmlForbidsInTheValueOfAnAttributeIsRefusedAsWell(Text forbidden) {
    var document = composer.compose(Fixtures.withEvidenceAt("https://example.invalid/" + forbidden.text() + "/page"));
    for (Renderer renderer : List.of(xhtml, akn)) {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> renderer.render(document), renderer.getClass().getSimpleName());
      assertTrue(e.getMessage().contains("InvalidXMLCharInDOM"), e.getMessage());
    }
  }

  @Test
  void theMessageOfTheDomNamesTheCharacterThatIsRefused() {
    var document = composer.compose(Fixtures.withPurpose("a\u0001b"));
    assertTrue(assertThrows(IllegalArgumentException.class, () -> xhtml.render(document)).getMessage().contains("0x1"));
    assertTrue(assertThrows(IllegalArgumentException.class, () -> akn.render(document)).getMessage().contains("0x1"));
    var fffe = composer.compose(Fixtures.withPurpose("a￾b"));
    assertTrue(assertThrows(IllegalArgumentException.class, () -> xhtml.render(fffe)).getMessage().contains("0xfffe"), "the JDK's writer would have written it, and the file would not parse");
  }

  @Test
  void aDocumentThatIsRefusedWritesNothing() {
    StringBuilder out = new StringBuilder();
    var document = composer.compose(Fixtures.withPurpose("a\u0001b"));
    assertThrows(IllegalArgumentException.class, () -> xhtml.render(document, out));
    assertThrows(IllegalArgumentException.class, () -> akn.render(document, out));
    assertEquals("", out.toString(), "nothing of a file that cannot be read is written");
  }

  @ParameterizedTest
  @MethodSource("forbidden")
  void theMarkdownRendererWritesAnyText(Text forbidden) {
    String purpose = "The purpose " + forbidden.text() + " of the paper.";
    String markdown = new MarkdownRenderer().render(composer.compose(Fixtures.withPurpose(purpose)));
    assertTrue(markdown.contains(purpose), "Markdown has no characters that it cannot hold");
  }

  // ------------------------------------------------------------------------------------------------ what XML allows

  @ParameterizedTest
  @MethodSource("allowed")
  void aCharacterThatXmlAllowsInTextIsReadBackExactlyFromTheXhtmlAndFromTheAkomaNtosoFile(Text allowed) throws Exception {
    String purpose = "x" + allowed.text() + "y";
    var document = composer.compose(Fixtures.withPurpose(purpose));
    List<String> spans = texts(parse(xhtml.render(document)), "http://www.w3.org/1999/xhtml", "span");
    assertTrue(spans.contains(purpose), "the purpose is a span of its own: " + spans);
    assertTrue(texts(parse(akn.render(document)), AKN, "p").contains(purpose), "the purpose is the text of a p");
  }

  @ParameterizedTest
  @MethodSource("allowedAndNotInALink")
  void aCharacterThatXmlAllowsAndALinkCannotHoldIsRefusedByTheLink(Text allowed) {
    assertThrows(IllegalArgumentException.class, () -> Fixtures.withEvidenceAt("https://example.invalid/x" + allowed.text() + "y"));
  }

  @ParameterizedTest
  @MethodSource("allowedAndInALink")
  void aCharacterThatXmlAllowsInTheValueOfAnAttributeIsReadBackExactlyFromTheXhtmlAndFromTheAkomaNtosoFile(Text allowed) throws Exception {
    String source = "https://example.invalid/x" + allowed.text() + "y";
    var document = composer.compose(Fixtures.withEvidenceAt(source));
    assertEquals(List.of(source), attributes(parse(xhtml.render(document)), "data-link"));
    assertEquals(List.of(source), attributes(parse(akn.render(document)), "href"));
  }

  @ParameterizedTest
  @MethodSource("allowed")
  void theMarkdownRendererWritesTheCharactersThatXmlAllowsToo(Text allowed) {
    String purpose = "x" + allowed.text() + "y";
    assertTrue(new MarkdownRenderer().render(composer.compose(Fixtures.withPurpose(purpose))).contains(purpose));
  }
}
