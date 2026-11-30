package io.github.metavacua.rule11.render.akn;

import static io.github.metavacua.rule11.render.akn.AknSupport.AKN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.render.xml.XmlElement;
import io.github.metavacua.rule11.render.xml.XmlNode;
import io.github.metavacua.rule11.render.xml.XmlText;

/** The metadata block: read from XML into {@link XmlElement}s with {@link GenericTag}s, exactly as far as the elements, namespaces, attributes and text go. */
class AknMetaTest {

  private static XmlElement parse(String xml) { return AknMeta.parse(xml).element(); }

  private static XmlElement child(XmlElement parent, int index) { return (XmlElement) parent.children().get(index); }

  private static String meta(String inside) { return "<meta xmlns=\"" + AKN + "\">" + inside + "</meta>"; }

  // ------------------------------------------------------------------------------------------------ what is read

  @Test
  void aMetaElementIsReadWithItsNamespaceItsAttributesInTheOrderWrittenAndItsChildren() {
    XmlElement meta = parse(AknSupport.metaXml());
    assertEquals(new GenericTag(AKN, "meta", false), meta.tag());
    assertEquals(List.of("identification", "classification", "references"), meta.children().stream().map(c -> ((XmlElement) c).tag().local()).toList());
    XmlElement identification = child(meta, 0);
    assertEquals(Map.of("source", "#proponent"), identification.attributes());
    XmlElement work = child(identification, 0);
    XmlElement author = child(work, 3);
    assertEquals("FRBRauthor", author.tag().local());
    assertEquals(List.of("href", "as"), List.copyOf(author.attributes().keySet()), "the attributes are in the order they were written, not in alphabetical order");
    assertEquals(List.of("#proponent", "#author"), List.copyOf(author.attributes().values()));
    assertEquals(List.of(), author.children());
  }

  @Test
  void aWholeAkomaNtosoDocumentGivesItsMetaElement() {
    String document = "<?xml version=\"1.0\"?><akomaNtoso xmlns=\"" + AKN + "\"><doc name=\"x\"><meta><identification source=\"#a\"/></meta><mainBody/></doc></akomaNtoso>";
    XmlElement meta = parse(document);
    assertEquals(new GenericTag(AKN, "meta", false), meta.tag());
    assertEquals(1, meta.children().size());
  }

  @Test
  void theWhiteSpaceThatOnlyLaysOutAFileBetweenElementsIsNotCarriedAndTheElementIsNotInline() {
    XmlElement meta = parse("<meta xmlns=\"" + AKN + "\">\n  <references source=\"#a\">\n    <TLCPerson eId=\"a\" href=\"/p\" showAs=\"A\"/>\n    <TLCRole eId=\"r\" href=\"/r\" showAs=\"R\"/>\n  </references>\n</meta>");
    assertFalse(meta.tag().inline());
    XmlElement references = child(meta, 0);
    assertFalse(references.tag().inline());
    assertEquals(2, references.children().size());
    assertTrue(references.children().stream().allMatch(c -> c instanceof XmlElement));
  }

  @Test
  void anElementWithTextIsInlineAndKeepsItsTextExactly() {
    XmlElement note = child(child(parse(meta("<notes source=\"#a\"><note eId=\"n\"><p>  padded  text &amp; more </p></note></notes>")), 0), 0);
    XmlElement p = child(note, 0);
    assertTrue(p.tag().inline());
    assertEquals(List.of(new XmlText("  padded  text & more ")), p.children());
    assertFalse(note.tag().inline(), "the note holds elements only");
  }

  @Test
  void anElementWithMixedContentIsInlineAndKeepsAllItsTextIncludingWhiteSpaceBetweenElements() {
    XmlElement p = child(child(child(parse(meta("<notes><note eId=\"n\"><p>one <b>two</b> <i>three</i> four</p></note></notes>")), 0), 0), 0);
    assertTrue(p.tag().inline());
    List<XmlNode> children = p.children();
    assertEquals(new XmlText("one "), children.get(0));
    assertEquals("b", ((XmlElement) children.get(1)).tag().local());
    assertEquals(new XmlText(" "), children.get(2));
    assertEquals("i", ((XmlElement) children.get(3)).tag().local());
    assertEquals(new XmlText(" four"), children.get(4));
  }

  @Test
  void commentsAndProcessingInstructionsAreNotCarriedAndCdataIsText() {
    XmlElement p = child(child(child(parse(meta("<notes><!-- a comment --><note eId=\"n\"><?target data?><p>a<!-- c -->b<![CDATA[ <c> ]]>d</p></note></notes>")), 0), 0), 0);
    assertEquals(List.of(new XmlText("ab <c> d")), p.children());
  }

  @Test
  void anAttributeInTheXmlNamespaceKeepsItsPrefix() {
    XmlElement p = child(child(child(parse(meta("<notes><note eId=\"n\"><p xml:lang=\"fr\" class=\"c\">oui</p></note></notes>")), 0), 0), 0);
    assertEquals(List.of("xml:lang", "class"), List.copyOf(p.attributes().keySet()));
    assertEquals("fr", p.attributes().get("xml:lang"));
  }

  @Test
  void anElementOfAnotherNamespaceKeepsItsNamespaceAndAnElementInNoNamespaceKeepsThat() {
    XmlElement meta = parse("<meta xmlns=\"" + AKN + "\" xmlns:x=\"urn:example:x\"><proprietary source=\"#a\"><x:thing/></proprietary></meta>");
    XmlElement thing = child(child(meta, 0), 0);
    assertEquals("urn:example:x", thing.tag().namespace());
    assertEquals("thing", thing.tag().local());
    XmlElement proprietary = child(parse("<meta xmlns=\"" + AKN + "\"><proprietary><bare xmlns=\"\"/></proprietary></meta>"), 0);
    assertEquals(new GenericTag(AKN, "proprietary", false), proprietary.tag());
    assertEquals(new GenericTag("", "bare", false), child(proprietary, 0).tag());
  }

  @Test
  void anAttributeInAnotherNamespaceCannotBeCarriedAndSaysSo() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> parse("<meta xmlns=\"" + AKN + "\" xmlns:x=\"urn:example:x\"><proprietary x:flag=\"1\"/></meta>"));
    assertTrue(e.getMessage().contains("urn:example:x") && e.getMessage().contains("flag"), e.getMessage());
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
  void theRecordRefusesAnElementThatIsNotTheMetaElement() {
    assertThrows(IllegalArgumentException.class, () -> new AknMeta(XmlElement.of(AknTag.PREFACE).build()));
    assertThrows(IllegalArgumentException.class, () -> new AknMeta(XmlElement.of(new GenericTag("urn:example:other", "meta", false)).build()));
    new AknMeta(XmlElement.of(new GenericTag(AKN, "meta", false)).build());
  }

  @Test
  void anExternalEntityIsNeverRead(@TempDir Path dir) throws IOException {
    Path secret = dir.resolve("secret.txt");
    Files.writeString(secret, "THE-SECRET");
    String xml = "<?xml version=\"1.0\"?><!DOCTYPE meta [<!ENTITY leak SYSTEM \"" + secret.toUri() + "\">]><meta xmlns=\"" + AKN + "\"><notes><note eId=\"n\"><p>&leak;</p></note></notes></meta>";
    try {
      String text = child(child(child(parse(xml), 0), 0), 0).children().toString();
      assertFalse(text.contains("THE-SECRET"), text);
    } catch (IllegalArgumentException refused) {
      assertFalse(String.valueOf(refused.getMessage()).contains("THE-SECRET"));
    }
  }

  // ------------------------------------------------------------------------------------------------ files

  @Test
  void aFileIsReadInTheEncodingItsDeclarationGives(@TempDir Path dir) throws IOException {
    String xml = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><meta xmlns=\"" + AKN + "\"><notes><note eId=\"n\"><p>café</p></note></notes></meta>";
    Path file = dir.resolve("latin1.xml");
    Files.write(file, xml.getBytes(StandardCharsets.ISO_8859_1));
    XmlElement p = child(child(child(AknMeta.read(file).element(), 0), 0), 0);
    assertEquals(List.of(new XmlText("café")), p.children());
    Path utf8 = dir.resolve("utf8.xml");
    Files.writeString(utf8, "<meta xmlns=\"" + AKN + "\"><notes><note eId=\"n\"><p>— 😀</p></note></notes></meta>");
    assertEquals(List.of(new XmlText("— 😀")), child(child(child(AknMeta.read(utf8).element(), 0), 0), 0).children());
  }

  @Test
  void aFileThatIsNotThereIsAnIoError(@TempDir Path dir) {
    assertThrows(IOException.class, () -> AknMeta.read(dir.resolve("absent.xml")));
  }

  @Test
  void theRepositorysOwnCertificationHasAMetaElementThatIsCarriedWithItsWholeReferencesBlock() throws IOException {
    AknMeta original = AknMeta.read(AknSupport.ORIGINAL_CERTIFICATION);
    assertEquals(AknSupport.originalMeta(), original, "reading the file and reading its text give the same metadata");
    assertTrue(original.eIds().containsAll(Set.of("mclean", "author", "matter", "existing-law", "extension-of-law", "new-law")), "the references the renderer's marks point to: " + original.eIds());
    XmlElement references = original.element().children().stream().map(c -> (XmlElement) c).filter(c -> c.tag().local().equals("references")).findFirst().orElseThrow();
    assertEquals(original.eIds().size(), references.children().size(), "every element of the metadata that has an eId is in the references block");
  }
}
