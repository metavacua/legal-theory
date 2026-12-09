package io.github.metavacua.rule11.render.akn;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import io.github.metavacua.rule11.render.FileRelativeLinks;

/** What the tests of the Akoma Ntoso renderer share: the metadata and the options a rendering is made with, and a namespace-aware way to read the output. */
final class AknSupport {

  static final String AKN = "http://docs.oasis-open.org/legaldocml/ns/akn/3.0";

  /** The directory of the matter of the paper that the repository holds, from the root of the repository; evidence in it is linked by a path from the root, and made relative to the file that links it. */
  static final String MATTER_DIRECTORY = "docs/court-record/matters/platform-tos-constitutional-limits/";

  /** The root of the repository: the Maven project is two directories below it. */
  static final Path ROOT = Path.of("..", "..").toAbsolutePath().normalize();

  /** The directory that the generated files are written to, below the root; what a link is relative to. */
  static final Path GENERATED = ROOT.resolve("rd/rule11-types/generated");

  /** What the href of a link to the evidence in the matter's directory is, in a file of {@link #GENERATED}. */
  static final String TO_MATTER = "../../../" + MATTER_DIRECTORY;

  /** The links of the data, which are all from the root of the repository, as a file in {@link #GENERATED} holds them. */
  static FileRelativeLinks links() { return new FileRelativeLinks(ROOT, GENERATED); }

  /** The references of the metadata that is carried from the original certification, which are relative to the matter's directory, as a file in {@link #GENERATED} holds them. */
  static FileRelativeLinks metadataLinks() { return new FileRelativeLinks(ROOT.resolve(MATTER_DIRECTORY), GENERATED); }

  /** The repository's own certification, whose metadata block the renderer carries; the Maven project is two directories below the repository's root. */
  static final Path ORIGINAL_CERTIFICATION = Path.of("..", "..", "docs", "court-record", "matters", "platform-tos-constitutional-limits", "rule-11-certification.akn.xml");

  private AknSupport() { }

  /** The text of the repository's own certification, which must be where the Maven project's directory puts it. */
  static String originalXml() throws IOException {
    if (!Files.isRegularFile(ORIGINAL_CERTIFICATION)) {
      throw new AssertionError("the repository's certification is expected at " + ORIGINAL_CERTIFICATION.toAbsolutePath().normalize()
          + ", two directories above the Maven project's; the tests that read it run with the project's directory as the working directory");
    }
    return Files.readString(ORIGINAL_CERTIFICATION, StandardCharsets.UTF_8);
  }

  /** The metadata block of the repository's own certification. */
  static AknMeta originalMeta() throws IOException { return AknMeta.parse(originalXml()); }

  /** The renderer made with the metadata of the repository's own certification, whose proponent is the person it describes as {@code #mclean}. */
  static AknRenderer renderer(AknMeta meta) { return new AknRenderer(meta, options().withProponent(new MetaReference("mclean"))); }

  /** The metadata of the fixtures: a minimal valid {@code meta}, with the structure of the original certification's. */
  static String metaXml() {
    try (InputStream in = AknSupport.class.getResourceAsStream("/akn/meta.xml")) {
      if (in == null) throw new IllegalStateException("the test resource akn/meta.xml is missing");
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static AknOptions options() {
    return new AknOptions(Optional.of(new MetaReference("proponent")), links(), metadataLinks());
  }

  /** The renderer that the tests use: the fixtures' metadata, their proponent, and the links of a file in {@link #GENERATED}. */
  static AknRenderer renderer() {
    return new AknRenderer(metaXml(), options());
  }

  /** The renderer for the file that will be in the directory: the fixtures' metadata, their proponent, and links that are relative to that directory. */
  static AknRenderer renderer(Path directory) {
    return new AknRenderer(metaXml(), new AknOptions(Optional.of(new MetaReference("proponent")), new FileRelativeLinks(ROOT, directory), new FileRelativeLinks(ROOT.resolve(MATTER_DIRECTORY), directory)));
  }

  /** The XML as a namespace-aware DOM; an error in the XML fails the test. */
  static Document parse(String xml) {
    try {
      DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
      f.setNamespaceAware(true);
      f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    } catch (ParserConfigurationException | SAXException e) {
      throw new IllegalStateException("the XML is not well-formed: " + e.getMessage(), e);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** The node as XML text, written by the JDK's identity transform, with no declaration: for a message that shows a tree, and for a file that a tool reads. */
  static String xml(Node node) {
    try {
      Transformer identity = TransformerFactory.newDefaultInstance().newTransformer();
      identity.setOutputProperty(OutputKeys.METHOD, "xml");
      identity.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
      StringWriter out = new StringWriter();
      identity.transform(new DOMSource(node), new StreamResult(out));
      return out.toString();
    } catch (TransformerException e) {
      throw new IllegalStateException("the node cannot be written: " + e.getMessage(), e);
    }
  }

  /** The elements, in document order, of the Akoma Ntoso namespace with the local name, under {@code scope}. */
  static List<Element> elements(Node scope, String local) {
    NodeList found = scope instanceof Document d ? d.getElementsByTagNameNS(AKN, local) : ((Element) scope).getElementsByTagNameNS(AKN, local);
    List<Element> out = new ArrayList<>();
    for (int i = 0; i < found.getLength(); i++) out.add((Element) found.item(i));
    return out;
  }

  /** The element with the {@code eId}, which must be there exactly once. */
  static Element byEId(Document document, String eId) { return byAttribute(document, "eId", eId); }

  /** The element that is the node with the id: the element whose {@code GUID}, the application's own identifier, is the id; it must be there exactly once. */
  static Element byGuid(Document document, String id) { return byAttribute(document, "GUID", id); }

  private static Element byAttribute(Document document, String attribute, String value) {
    List<Element> found = new ArrayList<>();
    NodeList all = document.getElementsByTagNameNS("*", "*");
    for (int i = 0; i < all.getLength(); i++) {
      Element e = (Element) all.item(i);
      if (value.equals(e.getAttribute(attribute))) found.add(e);
    }
    if (found.size() != 1) throw new IllegalStateException("expected exactly one element with the " + attribute + " " + value + ", found " + found.size());
    return found.get(0);
  }

  /** The child elements of the Akoma Ntoso namespace of {@code parent}, in order. */
  static List<Element> children(Element parent) {
    List<Element> out = new ArrayList<>();
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && AKN.equals(e.getNamespaceURI())) out.add(e);
    }
    return out;
  }

  /** The child elements of {@code parent} with the local name. */
  static List<Element> children(Element parent, String local) {
    return children(parent).stream().filter(e -> e.getLocalName().equals(local)).toList();
  }

  /** The element that holds the {@code p} of a paragraph: its {@code content}, or, for a block container of the conclusions, the container itself. */
  static Element sentencesOf(Element paragraph) {
    if (paragraph.getLocalName().equals("blockContainer")) return paragraph;
    List<Element> content = children(paragraph, "content");
    if (content.size() != 1) throw new IllegalStateException("a paragraph has one content, but " + paragraph.getAttribute("eId") + " has " + content.size());
    return content.get(0);
  }

  /** The text of each {@code p} (and each {@code block}, the means of derivation) of a paragraph, in order. */
  static List<String> sentenceTexts(Element paragraph) {
    return children(sentencesOf(paragraph)).stream().filter(e -> e.getLocalName().equals("p") || e.getLocalName().equals("block")).map(Element::getTextContent).toList();
  }
}
