package io.github.metavacua.rule11.render.akn;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * The metadata block of an Akoma Ntoso document: the {@code meta} element, with the classification and the references that the rest of the document points to
 * ({@code #mclean}, {@code #new-law}), which belong to the matter and not to the paper. These are not derived from the typed objects. They are carried into every
 * rendering as they were found: the elements, their namespaces, their attributes and their text (but for a relative {@code href}, which the renderer makes relative to the
 * file that it writes, as it does for every link: see {@link AknOptions}). The white space that only lays out the file between elements,
 * the comments and the processing instructions are not carried, and neither are the declarations of namespaces (the writer declares what the elements need).
 * The block as it is read may have an {@code identification}, as the file that it is read from has; it identifies that file, and the renderer does not carry it:
 * it derives the identification of each document from its paper ({@link FrbrIdentity}).
 *
 * <p>It is a value. A DOM element is not one, so the block keeps its own copy of the element that it is made from, and hands out a copy of that on each access
 * ({@link #element()}): nothing that anyone holds can change it, and two blocks are equal if their elements are the same elements, by the JDK's own comparison of nodes
 * ({@link org.w3c.dom.Node#isEqualNode}).
 */
public final class AknMeta {

  /** The namespace of Akoma Ntoso 3.0 (OASIS LegalDocML). */
  static final String NAMESPACE = "http://docs.oasis-open.org/legaldocml/ns/akn/3.0";

  /** The block, in a document of its own that nothing else holds. */
  private final Element element;
  private final Set<String> eIds;

  /**
   * The metadata that the element holds: a copy of it is kept.
   *
   * @param element the {@code meta} element, in the Akoma Ntoso namespace; every {@code eId} in it is unique
   * @throws IllegalArgumentException if the element is not the {@code meta} element of Akoma Ntoso, or two elements in it have the same {@code eId}
   */
  public AknMeta(Element element) {
    Objects.requireNonNull(element, "element");
    if (!NAMESPACE.equals(element.getNamespaceURI()) || !"meta".equals(element.getLocalName())) {
      throw new IllegalArgumentException("the metadata block is the meta element of Akoma Ntoso, not {" + element.getNamespaceURI() + "}" + element.getLocalName());
    }
    this.eIds = Collections.unmodifiableSet(eIds(element));
    try {
      org.w3c.dom.Document own = DocumentBuilderFactory.newDefaultNSInstance().newDocumentBuilder().newDocument();
      own.appendChild(own.importNode(element, true));
      this.element = own.getDocumentElement();
    } catch (ParserConfigurationException e) {
      throw new IllegalStateException("the JDK has no DOM parser", e);
    }
  }

  /**
   * The metadata read from XML text: either a {@code meta} element, or a whole Akoma Ntoso document, whose first {@code meta} element is taken. External
   * entities and external DTDs are never read.
   *
   * @throws IllegalArgumentException if the text is not well-formed XML, has no {@code meta} element, or has one whose {@code eId}s are not unique
   */
  public static AknMeta parse(String xml) {
    Objects.requireNonNull(xml, "xml");
    try {
      return new MetaReader().read(new InputSource(new StringReader(xml)));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** The metadata read from a file, as {@link #parse(String)} reads text; the encoding is the one the file's XML declaration gives, UTF-8 by default. */
  public static AknMeta read(Path file) throws IOException {
    try (InputStream in = Files.newInputStream(file)) {
      return new MetaReader().read(new InputSource(in));
    }
  }

  /** A copy of the {@code meta} element, in a document of its own: it may be changed, and the metadata is not. */
  public Element element() { return (Element) element.cloneNode(true); }

  /** The {@code eId} of every element of the block, in document order. */
  public Set<String> eIds() { return eIds; }

  @Override public boolean equals(Object other) { return other instanceof AknMeta meta && element.isEqualNode(meta.element); }

  @Override public int hashCode() { return eIds.hashCode(); }

  @Override public String toString() { return "AknMeta" + eIds; }

  private static Set<String> eIds(Element meta) {
    Set<String> ids = new LinkedHashSet<>();
    NodeList below = meta.getElementsByTagNameNS("*", "*");
    for (int i = -1; i < below.getLength(); i++) {
      Element e = i < 0 ? meta : (Element) below.item(i);
      if (e.hasAttribute("eId") && !ids.add(e.getAttribute("eId"))) {
        throw new IllegalArgumentException("two elements of the metadata have the eId '" + e.getAttribute("eId") + "'");
      }
    }
    return ids;
  }
}
