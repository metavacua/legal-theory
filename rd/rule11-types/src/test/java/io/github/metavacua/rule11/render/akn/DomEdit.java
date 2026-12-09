package io.github.metavacua.rule11.render.akn;

import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Edits of a parsed Akoma Ntoso document, with which the tests seed defects into a document that is right. */
final class DomEdit {

  private DomEdit() { }

  /** The element that is the node with the id: the element whose {@code GUID} it is. */
  static Element element(Document d, String id) { return AknSupport.byGuid(d, id); }

  /** The sentences ({@code p}) of a paragraph, in order: those of its {@code content}, or, for a block container of the conclusions, its own. */
  static List<Element> sentences(Document d, String paragraphId) {
    return AknSupport.children(AknSupport.sentencesOf(element(d, paragraphId)), "p");
  }

  /** The first sentence of the paragraph whose text starts with {@code prefix}. */
  static Element sentence(Document d, String paragraphId, String prefix) {
    return sentences(d, paragraphId).stream().filter(p -> p.getTextContent().startsWith(prefix)).findFirst()
        .orElseThrow(() -> new IllegalStateException("the paragraph " + paragraphId + " has no sentence that starts with '" + prefix + "'"));
  }

  /** Replaces everything in the element by the text. */
  static void setText(Element e, String text) {
    while (e.getFirstChild() != null) e.removeChild(e.getFirstChild());
    if (!text.isEmpty()) e.appendChild(e.getOwnerDocument().createTextNode(text));
  }

  /** Replaces the first occurrence of {@code from} in the first text node that has it, and leaves the elements of the sentence as they are. */
  static void replaceInText(Element e, String from, String to) {
    for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n.getNodeType() == Node.TEXT_NODE && n.getNodeValue().contains(from)) {
        n.setNodeValue(n.getNodeValue().replace(from, to));
        return;
      }
    }
    throw new IllegalStateException("no text node of the element has '" + from + "'");
  }

  static void remove(Node n) { n.getParentNode().removeChild(n); }

  /** Replaces the element by its text. */
  static void unwrap(Element e) {
    Node text = e.getOwnerDocument().createTextNode(e.getTextContent());
    e.getParentNode().replaceChild(text, e);
  }

  /** Replaces every {@code ref} in the scope by its text. */
  static void unwrapRefs(Element scope) {
    for (Element ref : AknSupport.elements(scope, "ref")) unwrap(ref);
  }

  /** A new element of the Akoma Ntoso namespace, appended to the parent. */
  static Element append(Element parent, String local) {
    Element e = parent.getOwnerDocument().createElementNS(AknSupport.AKN, local);
    parent.appendChild(e);
    return e;
  }
}
