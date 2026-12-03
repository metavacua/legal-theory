package io.github.metavacua.rule11.render;

import java.io.IOException;
import java.io.StringWriter;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.DOMErrorHandler;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * How the XML renderers write: a DOM of the JDK, checked for what XML 1.0 cannot hold by the DOM's own normalisation, and written by the JDK's identity
 * transform. Text and attribute values are written exactly (a carriage return as a character reference, so that a parser reads it back). The only white
 * space added is a line feed and indentation between the children of an element that holds only elements and is not inline.
 */
public final class DomWriter {

  /** A new, empty, namespace-aware DOM, to be built by a renderer and written by {@link #write}. */
  public Document newDocument() {
    try {
      return DocumentBuilderFactory.newDefaultNSInstance().newDocumentBuilder().newDocument();
    } catch (ParserConfigurationException e) {
      throw new IllegalStateException("the JDK has no DOM parser", e);
    }
  }

  /**
   * A new element of the namespace, the last child of the parent, with the attributes given as names and values in turn (attributes that are in no namespace). The
   * element is made in the parent's own document, which is the one that {@link #write} will write.
   *
   * @throws IllegalArgumentException if an attribute has a name and no value
   */
  public static Element element(Element parent, String namespace, String name, String... attributes) {
    if (attributes.length % 2 != 0) throw new IllegalArgumentException("attributes are given as names and values in turn: " + java.util.Arrays.toString(attributes));
    Element child = parent.getOwnerDocument().createElementNS(namespace, name);
    for (int i = 0; i < attributes.length; i += 2) child.setAttributeNS(null, attributes[i], attributes[i + 1]);
    parent.appendChild(child);
    return child;
  }

  /**
   * Writes the document as UTF-8 XML. The document is changed by it, with the layout and by the DOM's normalisation, and writing it again gives the same text.
   *
   * @param inline the local names of the elements whose content is inline (a paragraph, a heading, a span): white space there is part of the text, so none is added
   * @throws IllegalArgumentException with the message of the DOM if it holds a character that XML 1.0 forbids (U+0001, U+FFFE, a lone surrogate, ...)
   */
  public void write(Document dom, Set<String> inline, Appendable out) throws IOException {
    layOut(dom.getDocumentElement(), inline, 0);
    dom.getDomConfig().setParameter("well-formed", true);
    dom.getDomConfig().setParameter("error-handler", (DOMErrorHandler) error -> { throw new IllegalArgumentException(error.getMessage()); });
    dom.normalizeDocument();
    dom.setXmlStandalone(true);   // without it the JDK writes standalone="no" into the declaration
    StringWriter xml = new StringWriter();
    try {
      Transformer identity = TransformerFactory.newDefaultInstance().newTransformer();
      identity.setOutputProperty(OutputKeys.METHOD, "xml");   // else the JDK takes a root named html, in no namespace, for HTML: no declaration, and <meta> unclosed
      identity.transform(new DOMSource(dom), new StreamResult(xml));
    } catch (TransformerException e) {
      throw new IllegalStateException("the JDK could not write a document that it had checked", e);
    }
    out.append(xml.toString());
  }

  /** Puts a line feed and the indentation before each child of an element that holds only elements, and before its end tag. */
  private static void layOut(Element element, Set<String> inline, int depth) {
    boolean block = element.getFirstChild() != null && !inline.contains(element.getLocalName());
    for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) block &= child instanceof Element;
    if (!block) return;
    for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
      element.insertBefore(element.getOwnerDocument().createTextNode("\n" + "  ".repeat(depth + 1)), child);
      layOut((Element) child, inline, depth + 1);
    }
    element.appendChild(element.getOwnerDocument().createTextNode("\n" + "  ".repeat(depth)));
  }
}
