package io.github.metavacua.rule11.render.akn;

import java.io.IOException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Attr;
import org.w3c.dom.Comment;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.ProcessingInstruction;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Reads the {@code meta} element of an Akoma Ntoso document with the JDK's DOM parser, into a document of its own. Comments and processing instructions
 * are dropped, and so are the declarations of namespaces. An element that has elements and no text of its own is a block: the white space between its
 * elements only lays the file out, and is dropped. An element that has text, whether alone or mixed with elements, keeps all of it.
 */
final class MetaReader {

  AknMeta read(InputSource xml) throws IOException {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultNSInstance();
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");   // no external entity and no external DTD is read
      factory.setIgnoringComments(true);
      factory.setCoalescing(true);   // CDATA is text
      DocumentBuilder builder = factory.newDocumentBuilder();
      builder.setErrorHandler(new DefaultHandler());   // an error is thrown, and not also printed
      NodeList found = builder.parse(xml).getElementsByTagNameNS(AknMeta.NAMESPACE, "meta");
      if (found.getLength() == 0) throw new IllegalArgumentException("the XML has no meta element in the Akoma Ntoso namespace");
      Document own = builder.newDocument();
      Element meta = (Element) own.importNode(found.item(0), true);
      own.appendChild(meta);
      tidy(meta);
      return new AknMeta(meta);
    } catch (ParserConfigurationException e) {
      throw new IllegalStateException("the JDK has no DOM parser", e);
    } catch (SAXException e) {
      throw new IllegalArgumentException("the metadata is not well-formed XML: " + e.getMessage(), e);
    }
  }

  /** Drops what is not carried, in the element and below it. */
  private static void tidy(Element element) {
    NamedNodeMap attributes = element.getAttributes();
    for (int i = attributes.getLength() - 1; i >= 0; i--) {
      Attr attribute = (Attr) attributes.item(i);
      if (XMLConstants.XMLNS_ATTRIBUTE_NS_URI.equals(attribute.getNamespaceURI())) element.removeAttributeNode(attribute);
    }
    boolean hasElement = false;
    boolean hasText = false;
    Node child = element.getFirstChild();
    while (child != null) {
      Node next = child.getNextSibling();
      if (child instanceof Element e) {
        hasElement = true;
        tidy(e);
      } else if (child instanceof Comment || child instanceof ProcessingInstruction) {
        element.removeChild(child);
      } else {
        hasText |= !child.getTextContent().isBlank();
      }
      child = next;
    }
    if (hasElement && !hasText) {
      child = element.getFirstChild();
      while (child != null) {
        Node next = child.getNextSibling();
        if (!(child instanceof Element)) element.removeChild(child);
        child = next;
      }
    }
  }
}
