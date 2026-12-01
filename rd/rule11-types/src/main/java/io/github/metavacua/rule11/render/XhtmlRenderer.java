package io.github.metavacua.rule11.render;

import java.io.IOException;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import javax.xml.XMLConstants;

import org.w3c.dom.Element;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;

/**
 * XHTML5, in its XML serialisation. The format is specified in {@code spec/xhtml-format.md}. Every node of the document is an element that names its
 * type and level; every sentence is a {@code p} that names its type; every clause and every span is a {@code span}; and all text is inside a span that names
 * its source. A checker therefore needs nothing but the file to decide whether the document has the structure of Rule 11.
 *
 * <p>The document is built as a DOM of the JDK and written by {@link DomWriter}: text is written exactly, and the only white space is a line feed and
 * indentation between the blocks ({@code html}, {@code head}, {@code body}, {@code article}, {@code section}). The {@code data-link} of a datum is its link as the
 * {@link LinkPolicy} gives it: the checks of the format compare it with the link in the data, so the paper is written with {@link LinkPolicy#AS_GIVEN}.
 *
 * <p>The format is keyed by the simple names of the Java types: {@code data-type} is the simple name of the record that is the node or the sentence. That is deliberate. The
 * grammar of the format is generated from the types, so a type that is renamed is a change of the format, and the oracles of the format notice it.
 */
public final class XhtmlRenderer implements Renderer {

  private static final String NAMESPACE = "http://www.w3.org/1999/xhtml";

  /** The elements whose content is inline: a heading, a sentence, a clause and a span hold text, and white space inside them is part of it. */
  private static final Set<String> INLINE = Set.of("h1", "h2", "h3", "h4", "h5", "p", "span");

  private static final String STYLE = "body{font-family:Georgia,serif;max-width:46em;margin:2em auto;padding:0 1em;line-height:1.5;color:#1a1a1a;background:#fdfdfb}"
      + "h1{font-size:1.6em}h2{margin-top:1.8em;border-bottom:1px solid #ccc}h3{margin-top:1.4em}h4,h5{margin:1.1em 0 .3em}p{margin:.4em 0}"
      + "section[data-type='IdentityParagraph'] p,section[data-type$='Paragraph'][data-id^='a_'] p{margin:.1em 0}"
      + "p[data-type='DerivationSentence']{white-space:pre-wrap;font-family:ui-monospace,Menlo,Consolas,monospace;font-size:.9em;overflow-x:auto}";

  private final DomWriter xml = new DomWriter();
  private final HeadingLevels levels = new HeadingLevels();
  private final LinkPolicy links;

  /** @param links how the link of a datum is written in {@code data-link} */
  public XhtmlRenderer(LinkPolicy links) { this.links = Objects.requireNonNull(links, "links"); }

  @Override public String extension() { return "xhtml"; }

  @Override public void render(Document<? extends SignaturePart> document, Appendable out) throws IOException {
    org.w3c.dom.Document dom = xml.newDocument();
    Element html = dom.createElementNS(NAMESPACE, "html");
    dom.appendChild(html);
    html.setAttributeNS(null, "lang", "en");
    html.setAttributeNS(XMLConstants.XML_NS_URI, "xml:lang", "en");
    Element head = add(html, "head");
    add(head, "meta", "charset", "utf-8");
    add(head, "title").setTextContent(document.identity().title().text());
    add(head, "style").setTextContent(STYLE);
    String state = switch (document.signature()) {
      case UnsignedPart u -> "unsigned";
      case SignedPart s -> "signed";
    };
    Element article = add(add(html, "body"), "article", "data-type", "Document", "data-state", state, "data-id", document.id());
    for (Node n : document.children()) node(article, n, document);
    xml.write(dom, INLINE, out);
  }

  /** A new element of XHTML, the last child of the parent, with the attributes given as names and values in turn. */
  private static Element add(Element parent, String name, String... attributes) {
    return DomWriter.element(parent, NAMESPACE, name, attributes);
  }

  private void node(Element into, Node node, Node parent) {
    Element section = add(into, "section", "data-level", node.level().name().toLowerCase(Locale.ROOT), "data-type", node.getClass().getSimpleName(), "data-id", node.id());
    node.heading().ifPresent(h -> {
      Element heading = add(section, "h" + levels.of(node, parent));
      for (Span s : h.spans()) span(heading, s);
    });
    for (Sentence s : node.sentences()) sentence(section, s);
    for (Node c : node.children()) node(section, c, node);
  }

  private void sentence(Element parent, Sentence s) {
    Element p = add(parent, "p", "data-type", s.getClass().getSimpleName());
    for (Clause c : s.clauses()) {
      Element clause = add(p, "span", "data-level", "clause");
      for (Span sp : c.spans()) span(clause, sp);
    }
  }

  private void span(Element parent, Span s) {
    Element span = switch (s) {
      case RuleSpan r -> add(parent, "span", "class", "rule", "data-words", r.words().name(), "data-provision", r.words().provision().id());
      case Content c -> add(parent, "span", "class", "content", "data-origin", c.origin().toString());
      case Datum d -> {
        Element datum = add(parent, "span", "class", "datum", "data-origin", d.origin().toString());
        d.link().ifPresent(l -> datum.setAttributeNS(null, "data-link", links.href(l).toString()));
        yield datum;
      }
      case Numeral n -> add(parent, "span", "class", "numeral");
      case Punctuation p -> add(parent, "span", "class", "punctuation");
    };
    span.setTextContent(s.text());
  }
}
