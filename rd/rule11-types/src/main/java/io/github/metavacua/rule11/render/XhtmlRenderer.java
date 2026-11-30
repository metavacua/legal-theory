package io.github.metavacua.rule11.render;

import java.io.IOException;
import java.util.Locale;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Level;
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
import io.github.metavacua.rule11.render.xml.XmlElement;
import io.github.metavacua.rule11.render.xml.XmlWriter;

/**
 * XHTML5, in its XML serialisation. The format is specified in {@code spec/xhtml-format.md}. Every node of the document is an element that names its
 * type and level; every sentence is a {@code p} that names its type; every clause and every span is a {@code span}; and all text is inside a span that names
 * its source. A checker therefore needs nothing but the file to decide whether the document has the structure of Rule 11.
 */
public final class XhtmlRenderer implements Renderer {

  private static final String STYLE = "body{font-family:Georgia,serif;max-width:46em;margin:2em auto;padding:0 1em;line-height:1.5;color:#1a1a1a;background:#fdfdfb}"
      + "h1{font-size:1.6em}h2{margin-top:1.8em;border-bottom:1px solid #ccc}h3{margin-top:1.4em}h4,h5{margin:1.1em 0 .3em}p{margin:.4em 0}"
      + "section[data-type='IdentityParagraph'] p,section[data-type$='Paragraph'][data-id^='a_'] p{margin:.1em 0}";

  @Override public String extension() { return "xhtml"; }

  @Override public void render(Document<? extends SignaturePart> document, Appendable out) throws IOException {
    java.io.StringWriter sw = new java.io.StringWriter();
    new XmlWriter("<!DOCTYPE html>").write(tree(document), sw);
    out.append(sw.toString());
  }

  /** The document as an XML tree, before it is written. */
  XmlElement tree(Document<? extends SignaturePart> document) {
    String state = switch (document.signature()) {
      case UnsignedPart u -> "unsigned";
      case SignedPart s -> "signed";
    };
    XmlElement.Builder article = XmlElement.of(XhtmlTag.ARTICLE).attr("data-type", "Document").attr("data-state", state).attr("data-id", document.id());
    for (Node n : document.children()) article.child(node(n, document));
    String title = document.identity().title().text();
    XmlElement head = XmlElement.of(XhtmlTag.HEAD).child(XmlElement.of(XhtmlTag.META).attr("charset", "utf-8").build())
        .child(XmlElement.of(XhtmlTag.TITLE).text(title).build()).child(XmlElement.of(XhtmlTag.STYLE).text(STYLE).build()).build();
    return XmlElement.of(XhtmlTag.HTML).attr("lang", "en").attr("xml:lang", "en").child(head)
        .child(XmlElement.of(XhtmlTag.BODY).child(article.build()).build()).build();
  }

  private XmlElement node(Node node, Node parent) {
    XmlElement.Builder b = XmlElement.of(XhtmlTag.SECTION).attr("data-level", node.level().name().toLowerCase(Locale.ROOT))
        .attr("data-type", node.getClass().getSimpleName()).attr("data-id", node.id());
    node.heading().ifPresent(h -> b.child(heading(h, headingLevel(node, parent))));
    for (Sentence s : node.sentences()) b.child(sentence(s));
    for (Node c : node.children()) b.child(node(c, node));
    return b.build();
  }

  private XmlElement heading(Heading h, int level) {
    XmlElement.Builder b = XmlElement.of(XhtmlTag.heading(level));
    for (Span s : h.spans()) b.child(span(s));
    return b.build();
  }

  private int headingLevel(Node node, Node parent) {
    return switch (node.level()) {
      case DOCUMENT -> 1;
      case PART -> 2;
      case SECTION -> node.id().equals("identity") ? 1 : 3;
      case SUBSECTION -> 4;
      case PARAGRAPH -> parent.level() == Level.SUBSECTION ? 5 : 4;
    };
  }

  private XmlElement sentence(Sentence s) {
    XmlElement.Builder p = XmlElement.of(XhtmlTag.P).attr("data-type", s.getClass().getSimpleName());
    for (Clause c : s.clauses()) {
      XmlElement.Builder clause = XmlElement.of(XhtmlTag.SPAN).attr("data-level", "clause");
      for (Span sp : c.spans()) clause.child(span(sp));
      p.child(clause.build());
    }
    return p.build();
  }

  private XmlElement span(Span s) {
    XmlElement.Builder b = XmlElement.of(XhtmlTag.SPAN);
    switch (s) {
      case RuleSpan r -> b.attr("class", "rule").attr("data-words", r.words().name()).attr("data-provision", r.words().provision().id());
      case Content c -> b.attr("class", "content").attr("data-origin", c.origin().toString());
      case Datum d -> {
        b.attr("class", "datum").attr("data-origin", d.origin().toString());
        d.link().ifPresent(l -> b.attr("data-link", l));
      }
      case Numeral n -> b.attr("class", "numeral");
      case Punctuation p -> b.attr("class", "punctuation");
    }
    return b.text(s.text()).build();
  }
}
