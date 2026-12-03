package io.github.metavacua.rule11.render.akn;

import static io.github.metavacua.rule11.render.akn.AknSupport.AKN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.xml.XMLConstants;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** The metadata block: read from XML into an element of the JDK's DOM, exactly as far as the elements, namespaces, attributes and text go. */
class AknMetaTest {

  private static Element parse(String xml) { return AknMeta.parse(xml).element(); }

  private static String meta(String inside) { return "<meta xmlns=\"" + AKN + "\">" + inside + "</meta>"; }

  /** The child elements of an element, in order. */
  private static List<Element> elements(Element parent) {
    List<Element> out = new ArrayList<>();
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element e) out.add(e);
    return out;
  }

  private static Element child(Element parent, int index) { return elements(parent).get(index); }

  /** The children of an element, all of them, as short descriptions: the text of a text node, the name of an element. */
  private static List<String> content(Element parent) {
    List<String> out = new ArrayList<>();
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) out.add(n instanceof Element e ? "<" + e.getLocalName() + ">" : n.getNodeName() + ":" + n.getNodeValue());
    return out;
  }

  // ------------------------------------------------------------------------------------------------ what is read

  @Test
  void aMetaElementIsReadWithItsNamespaceItsAttributesAndItsChildren() {
    Element meta = parse(AknSupport.metaXml());
    assertEquals(AKN, meta.getNamespaceURI());
    assertEquals("meta", meta.getLocalName());
    assertEquals(List.of("identification", "classification", "references"), elements(meta).stream().map(Element::getLocalName).toList());
    Element identification = child(meta, 0);
    assertEquals("#proponent", identification.getAttribute("source"));
    assertEquals(1, identification.getAttributes().getLength(), "the declaration of the namespace is not an attribute that is carried");
    Element author = child(child(identification, 0), 3);
    assertEquals("FRBRauthor", author.getLocalName());
    assertEquals(2, author.getAttributes().getLength());
    assertEquals("#proponent", author.getAttribute("href"));
    assertEquals("#author", author.getAttribute("as"));
    assertEquals(0, author.getChildNodes().getLength());
  }

  @Test
  void aWholeAkomaNtosoDocumentGivesItsMetaElement() {
    String document = "<?xml version=\"1.0\"?><akomaNtoso xmlns=\"" + AKN + "\"><doc name=\"x\"><meta><identification source=\"#a\"/></meta><mainBody/></doc></akomaNtoso>";
    Element meta = parse(document);
    assertEquals(AKN, meta.getNamespaceURI());
    assertEquals("meta", meta.getLocalName());
    assertEquals(1, elements(meta).size());
  }

  @Test
  void theWhiteSpaceThatOnlyLaysOutAFileBetweenElementsIsNotCarried() {
    Element meta = parse("<meta xmlns=\"" + AKN + "\">\n  <references source=\"#a\">\n    <TLCPerson eId=\"a\" href=\"/p\" showAs=\"A\"/>\n    <TLCRole eId=\"r\" href=\"/r\" showAs=\"R\"/>\n  </references>\n</meta>");
    assertEquals(List.of("<references>"), content(meta));
    assertEquals(List.of("<TLCPerson>", "<TLCRole>"), content(child(meta, 0)));
  }

  @Test
  void anElementWithTextKeepsItsTextExactly() {
    Element note = child(child(parse(meta("<notes source=\"#a\"><note eId=\"n\"><p>  padded  text &amp; more </p></note></notes>")), 0), 0);
    assertEquals(List.of("#text:  padded  text & more "), content(child(note, 0)));
    assertEquals(List.of("<p>"), content(note), "the note holds elements only");
  }

  @Test
  void anElementWithMixedContentKeepsAllItsTextIncludingWhiteSpaceBetweenElements() {
    Element p = child(child(child(parse(meta("<notes><note eId=\"n\"><p>one <b>two</b> <i>three</i> four</p></note></notes>")), 0), 0), 0);
    assertEquals(List.of("#text:one ", "<b>", "#text: ", "<i>", "#text: four"), content(p));
  }

  @Test
  void anElementWithOnlyWhiteSpaceAndNoElementKeepsIt() {
    Element p = child(child(child(parse(meta("<notes><note eId=\"n\"><p> </p></note></notes>")), 0), 0), 0);
    assertEquals(List.of("#text: "), content(p));
  }

  @Test
  void commentsAndProcessingInstructionsAreNotCarriedAndCdataIsText() {
    Element p = child(child(child(parse(meta("<notes><!-- a comment --><note eId=\"n\"><?target data?><p>a<!-- c -->b<![CDATA[ <c> ]]>d</p></note></notes>")), 0), 0), 0);
    assertEquals(List.of("#text:ab <c> d"), content(p), "one text node");
    assertEquals(List.of("<note>"), content(child(parse(meta("<notes><!-- a comment --><note eId=\"n\"><?target data?><p>x</p></note></notes>")), 0)));
    assertEquals(List.of("<p>"), content(child(child(parse(meta("<notes><note eId=\"n\"><?target data?><p>x</p></note></notes>")), 0), 0)), "no processing instruction");
  }

  @Test
  void anAttributeInTheXmlNamespaceKeepsItsPrefixAndItsNamespace() {
    Element p = child(child(child(parse(meta("<notes><note eId=\"n\"><p xml:lang=\"fr\" class=\"c\">oui</p></note></notes>")), 0), 0), 0);
    assertEquals(2, p.getAttributes().getLength());
    assertEquals("fr", p.getAttributeNS(XMLConstants.XML_NS_URI, "lang"));
    assertEquals("fr", p.getAttribute("xml:lang"));
    assertEquals("c", p.getAttribute("class"));
  }

  @Test
  void anElementOfAnotherNamespaceKeepsItsNamespaceAndAnElementInNoNamespaceKeepsThat() {
    Element meta = parse("<meta xmlns=\"" + AKN + "\" xmlns:x=\"urn:example:x\"><proprietary source=\"#a\"><x:thing/></proprietary></meta>");
    Element thing = child(child(meta, 0), 0);
    assertEquals("urn:example:x", thing.getNamespaceURI());
    assertEquals("thing", thing.getLocalName());
    Element proprietary = child(parse("<meta xmlns=\"" + AKN + "\"><proprietary><bare xmlns=\"\"/></proprietary></meta>"), 0);
    assertEquals(AKN, proprietary.getNamespaceURI());
    assertNull(child(proprietary, 0).getNamespaceURI());
    assertEquals("bare", child(proprietary, 0).getLocalName());
  }

  @Test
  void anAttributeInAnotherNamespaceIsCarriedWithItsNamespace() {
    Element proprietary = child(parse("<meta xmlns=\"" + AKN + "\" xmlns:x=\"urn:example:x\"><proprietary x:flag=\"1\" plain=\"2\"/></meta>"), 0);
    assertEquals("1", proprietary.getAttributeNS("urn:example:x", "flag"));
    assertEquals("2", proprietary.getAttribute("plain"));
    assertEquals(2, proprietary.getAttributes().getLength(), "and the declaration of the namespace is not an attribute that is carried: the writer declares what the names need");
  }

  @Test
  void theEIdsOfTheMetadataAreListedInDocumentOrder() {
    assertEquals(List.of("proponent", "author", "matter", "existing-law", "extension-of-law", "new-law"), List.copyOf(AknMeta.parse(AknSupport.metaXml()).eIds()));
  }

  // ------------------------------------------------------------------------------------------------ what is refused

  @Test
  void xmlThatIsNotWellFormedIsRefused() {
    assertThrows(IllegalArgumentException.class, () -> AknMeta.parse("<meta xmlns=\"" + AKN + "\"><references></meta>"));
    assertThrows(IllegalArgumentException.class, () -> AknMeta.parse(""));
  }

  @Test
  void xmlWithoutAMetaElementOfAkomaNtosoIsRefused() {
    assertThrows(IllegalArgumentException.class, () -> AknMeta.parse("<akomaNtoso xmlns=\"" + AKN + "\"><doc name=\"x\"/></akomaNtoso>"));
    assertThrows(IllegalArgumentException.class, () -> AknMeta.parse("<meta xmlns=\"urn:example:other\"/>"));
    assertThrows(IllegalArgumentException.class, () -> AknMeta.parse("<meta/>"));
  }

  @Test
  void aMetaElementWhoseEIdsAreNotUniqueIsRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> AknMeta.parse(meta("<references><TLCPerson eId=\"x\" href=\"/p\" showAs=\"P\"/><TLCRole eId=\"x\" href=\"/r\" showAs=\"R\"/></references>")));
    assertTrue(e.getMessage().contains("'x'"), e.getMessage());
  }

  @Test
  void theMetadataIsAValueNothingThatIsHeldCanChange() {
    AknMeta meta = AknMeta.parse(AknSupport.metaXml());
    Element given = meta.element();
    Element copy = meta.element();
    assertTrue(given.isEqualNode(copy));
    given.appendChild(given.getOwnerDocument().createElementNS(AKN, "proprietary"));
    given.getFirstChild().getAttributes().removeNamedItem("source");
    assertEquals(List.of("identification", "classification", "references"), elements(meta.element()).stream().map(Element::getLocalName).toList(), "a copy that is changed is not the block");
    assertTrue(meta.element().isEqualNode(copy));
    assertEquals(Set.of("proponent", "author", "matter", "existing-law", "extension-of-law", "new-law"), meta.eIds());
    assertThrows(UnsupportedOperationException.class, () -> meta.eIds().add("x"));
  }

  @Test
  void theMetadataThatIsMadeOfAnElementIsNotTheElementAndDoesNotFollowItWhenItChanges() {
    Element source = AknMeta.parse(AknSupport.metaXml()).element();
    AknMeta meta = new AknMeta(source);
    source.appendChild(source.getOwnerDocument().createElementNS(AKN, "proprietary"));
    assertEquals(List.of("identification", "classification", "references"), elements(meta.element()).stream().map(Element::getLocalName).toList());
    assertThrows(IllegalArgumentException.class, () -> new AknMeta(duplicate(source)), "the copy that was changed has two elements of one eId");
  }

  private static Element duplicate(Element meta) {
    Element copy = (Element) meta.cloneNode(true);
    Element references = elements(copy).get(2);
    references.appendChild(references.getFirstChild().cloneNode(true));
    return copy;
  }

  @Test
  void twoMetadataBlocksAreEqualIfTheirElementsAreTheSameElementsAndHaveTheSameHash() {
    AknMeta one = AknMeta.parse(AknSupport.metaXml());
    AknMeta another = AknMeta.parse(AknSupport.metaXml());
    assertEquals(one, another);
    assertEquals(one.hashCode(), another.hashCode());
    assertEquals(one, new AknMeta(another.element()));
    assertFalse(one.equals(AknMeta.parse(AknSupport.metaXml().replace("A test fixture", "Another keyword"))));
    assertFalse(one.equals(AknMeta.parse(meta("<references source=\"#a\"><TLCPerson eId=\"proponent\" href=\"/p\" showAs=\"P\"/></references>"))));
    assertFalse(one.equals(null));
    assertFalse(one.equals(one.element()), "an element is not a block");
    assertTrue(one.toString().contains("proponent"), one.toString());
  }

  @Test
  void aBlockIsMadeOfTheMetaElementOfAkomaNtosoAndOfNothingElse() {
    org.w3c.dom.Document dom = AknSupport.parse("<a/>");
    assertThrows(IllegalArgumentException.class, () -> new AknMeta(dom.createElementNS(AKN, "preface")));
    assertThrows(IllegalArgumentException.class, () -> new AknMeta(dom.createElementNS("urn:example:other", "meta")));
    assertThrows(NullPointerException.class, () -> new AknMeta(null));
    new AknMeta(dom.createElementNS(AKN, "meta"));
  }

  @Test
  void anExternalEntityIsNeverRead(@TempDir Path dir) throws IOException {
    Path secret = dir.resolve("secret.txt");
    Files.writeString(secret, "THE-SECRET");
    String xml = "<?xml version=\"1.0\"?><!DOCTYPE meta [<!ENTITY leak SYSTEM \"" + secret.toUri() + "\">]><meta xmlns=\"" + AKN + "\"><notes><note eId=\"n\"><p>&leak;</p></note></notes></meta>";
    try {
      String text = child(child(child(parse(xml), 0), 0), 0).getTextContent();
      assertFalse(text.contains("THE-SECRET"), text);
    } catch (IllegalArgumentException refused) {
      assertFalse(String.valueOf(refused.getMessage()).contains("THE-SECRET"));
    }
  }

  @Test
  void anErrorOfTheParserIsThrownAndNotAlsoPrintedToTheStandardErrorStream() {
    java.io.PrintStream original = System.err;
    java.io.ByteArrayOutputStream captured = new java.io.ByteArrayOutputStream();
    System.setErr(new java.io.PrintStream(captured, true, StandardCharsets.UTF_8));
    try {
      assertThrows(IllegalArgumentException.class, () -> AknMeta.parse("<meta xmlns=\"" + AKN + "\"><references></meta>"));
    } finally {
      System.setErr(original);
    }
    assertEquals("", captured.toString(StandardCharsets.UTF_8));
  }

  // ------------------------------------------------------------------------------------------------ files

  @Test
  void aFileIsReadInTheEncodingItsDeclarationGives(@TempDir Path dir) throws IOException {
    String xml = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><meta xmlns=\"" + AKN + "\"><notes><note eId=\"n\"><p>café</p></note></notes></meta>";
    Path file = dir.resolve("latin1.xml");
    Files.write(file, xml.getBytes(StandardCharsets.ISO_8859_1));
    assertEquals("café", child(child(child(AknMeta.read(file).element(), 0), 0), 0).getTextContent());
    Path utf8 = dir.resolve("utf8.xml");
    Files.writeString(utf8, "<meta xmlns=\"" + AKN + "\"><notes><note eId=\"n\"><p>— 😀</p></note></notes></meta>");
    assertEquals("— 😀", child(child(child(AknMeta.read(utf8).element(), 0), 0), 0).getTextContent());
  }

  @Test
  void aFileThatIsNotThereIsAnIoError(@TempDir Path dir) {
    assertThrows(IOException.class, () -> AknMeta.read(dir.resolve("absent.xml")));
  }

  @Test
  void theRepositorysOwnCertificationHasAMetaElementThatIsCarriedWithItsWholeReferencesBlock() throws IOException {
    AknMeta original = AknMeta.read(AknSupport.ORIGINAL_CERTIFICATION);
    assertTrue(AknSupport.originalMeta().element().isEqualNode(original.element()), "reading the file and reading its text give the same metadata");
    assertTrue(original.eIds().containsAll(Set.of("mclean", "author", "matter", "existing-law", "extension-of-law", "new-law")), "the references the renderer's marks point to: " + original.eIds());
    Element references = elements(original.element()).stream().filter(c -> c.getLocalName().equals("references")).findFirst().orElseThrow();
    assertEquals(original.eIds().size(), elements(references).size(), "every element of the metadata that has an eId is in the references block");
  }
}
