package io.github.metavacua.rule11.render.xml;

import java.io.IOException;
import java.io.Writer;
import java.util.Map;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

/**
 * Writes an {@link XmlElement} tree with the JDK's StAX writer, which escapes text and attribute values and declares namespaces. White space is
 * added only between the children of an element whose content is elements and not inline: inside an inline element (a paragraph, a heading, a span)
 * the text is written exactly as it is, because white space in mixed content is part of the text.
 */
public final class XmlWriter {

  private final String doctype;

  /** @param doctype a document type declaration to write after the XML declaration, such as {@code <!DOCTYPE html>}, or null for none */
  public XmlWriter(String doctype) { this.doctype = doctype; }

  public XmlWriter() { this(null); }

  public void write(XmlElement root, Writer out) throws IOException {
    try {
      XMLStreamWriter w = XMLOutputFactory.newDefaultFactory().createXMLStreamWriter(out);
      w.writeStartDocument("UTF-8", "1.0");
      w.writeCharacters("\n");
      if (doctype != null) { w.writeDTD(doctype); w.writeCharacters("\n"); }
      element(w, root, 0, null);
      w.writeCharacters("\n");
      w.writeEndDocument();
      w.flush();
    } catch (XMLStreamException e) {
      throw new IOException(e);
    }
  }

  private void element(XMLStreamWriter w, XmlElement e, int depth, String parentNamespace) throws XMLStreamException {
    String ns = e.tag().namespace();
    boolean empty = e.children().isEmpty();
    if (empty) w.writeEmptyElement(e.tag().local()); else w.writeStartElement(e.tag().local());
    if (!ns.equals(parentNamespace)) w.writeDefaultNamespace(ns);
    for (Map.Entry<String, String> a : e.attributes().entrySet()) w.writeAttribute(a.getKey(), a.getValue());
    if (empty) return;
    boolean indent = !e.tag().inline() && e.children().stream().allMatch(c -> c instanceof XmlElement);
    for (XmlNode c : e.children()) {
      if (indent) w.writeCharacters("\n" + "  ".repeat(depth + 1));
      switch (c) {
        case XmlElement child -> element(w, child, depth + 1, ns);
        case XmlText t -> w.writeCharacters(t.text());
      }
    }
    if (indent) w.writeCharacters("\n" + "  ".repeat(depth));
    w.writeEndElement();
  }
}
