package io.github.metavacua.rule11.render.akn;

import static javax.xml.stream.XMLStreamConstants.CDATA;
import static javax.xml.stream.XMLStreamConstants.CHARACTERS;
import static javax.xml.stream.XMLStreamConstants.COMMENT;
import static javax.xml.stream.XMLStreamConstants.END_DOCUMENT;
import static javax.xml.stream.XMLStreamConstants.END_ELEMENT;
import static javax.xml.stream.XMLStreamConstants.PROCESSING_INSTRUCTION;
import static javax.xml.stream.XMLStreamConstants.SPACE;
import static javax.xml.stream.XMLStreamConstants.START_ELEMENT;

import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.xml.XMLConstants;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import io.github.metavacua.rule11.render.xml.XmlElement;
import io.github.metavacua.rule11.render.xml.XmlNode;
import io.github.metavacua.rule11.render.xml.XmlText;

/**
 * Reads the {@code meta} element of an Akoma Ntoso document into {@link XmlElement}s with {@link GenericTag}s, with the JDK's StAX reader, which reports the
 * attributes of an element in the order they were written. An element is inline (the writer adds no white space inside it) if it has text, whether alone or
 * mixed with elements; an element that has only elements is not, and the white space between its elements, which only lays the file out, is dropped.
 */
final class MetaReader {

  AknMeta read(Reader xml) {
    try {
      return find(factory().createXMLStreamReader(xml));
    } catch (XMLStreamException e) {
      throw new IllegalArgumentException("the metadata is not well-formed XML: " + e.getMessage(), e);
    }
  }

  AknMeta read(InputStream xml) {
    try {
      return find(factory().createXMLStreamReader(xml));
    } catch (XMLStreamException e) {
      throw new IllegalArgumentException("the metadata is not well-formed XML: " + e.getMessage(), e);
    }
  }

  private static XMLInputFactory factory() {
    XMLInputFactory f = XMLInputFactory.newDefaultFactory();
    f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    f.setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, true);
    f.setProperty(XMLInputFactory.IS_COALESCING, true);
    return f;
  }

  /** The first {@code meta} element of the Akoma Ntoso namespace, wherever it is. */
  private AknMeta find(XMLStreamReader r) throws XMLStreamException {
    try {
      while (r.hasNext()) {
        if (r.next() == START_ELEMENT && AknTag.NAMESPACE.equals(r.getNamespaceURI()) && "meta".equals(r.getLocalName())) return new AknMeta(element(r));
      }
      throw new IllegalArgumentException("the XML has no meta element in the Akoma Ntoso namespace");
    } finally {
      r.close();
    }
  }

  /** Reads the element the reader stands at, and everything in it. The reader ends at the element's end. */
  private XmlElement element(XMLStreamReader r) throws XMLStreamException {
    String namespace = Objects.requireNonNullElse(r.getNamespaceURI(), "");
    String local = r.getLocalName();
    Map<String, String> attributes = attributes(r);
    List<XmlNode> children = new ArrayList<>();
    StringBuilder text = new StringBuilder();
    boolean hasElement = false;
    boolean open = true;
    while (open) {
      switch (r.next()) {
        case START_ELEMENT -> {
          flush(children, text);
          children.add(element(r));
          hasElement = true;
        }
        case END_ELEMENT -> {
          flush(children, text);
          open = false;
        }
        case CHARACTERS, CDATA, SPACE -> text.append(r.getText());
        case COMMENT, PROCESSING_INSTRUCTION -> { }
        case END_DOCUMENT -> throw new IllegalArgumentException("the XML ends inside the element " + local);
        default -> throw new IllegalArgumentException("an XML event of type " + r.getEventType() + " inside the element " + local + " cannot be carried");
      }
    }
    boolean significantText = children.stream().anyMatch(c -> c instanceof XmlText t && !t.text().isBlank());
    List<XmlNode> kept = hasElement && !significantText ? children.stream().filter(c -> c instanceof XmlElement).toList() : children;
    boolean inline = !kept.isEmpty() && (significantText || !hasElement);
    return new XmlElement(new GenericTag(namespace, local, inline), attributes, kept);
  }

  /** The attributes in the order written. An attribute in the XML namespace ({@code xml:lang}) keeps its prefix; any other namespaced attribute cannot be carried. */
  private static Map<String, String> attributes(XMLStreamReader r) {
    Map<String, String> attributes = new LinkedHashMap<>();
    for (int i = 0; i < r.getAttributeCount(); i++) {
      String namespace = Objects.requireNonNullElse(r.getAttributeNamespace(i), "");  // the reader gives null for an attribute in no namespace
      String name = r.getAttributeLocalName(i);
      if (namespace.isEmpty()) attributes.put(name, r.getAttributeValue(i));
      else if (namespace.equals(XMLConstants.XML_NS_URI)) attributes.put("xml:" + name, r.getAttributeValue(i));
      else throw new IllegalArgumentException("the attribute " + name + " in the namespace " + namespace + " cannot be carried");
    }
    return attributes;
  }

  private static void flush(List<XmlNode> children, StringBuilder text) {
    if (text.length() == 0) return;
    children.add(new XmlText(text.toString()));
    text.setLength(0);
  }
}
