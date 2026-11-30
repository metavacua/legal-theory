package io.github.metavacua.rule11.render.akn;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.render.xml.XmlElement;
import io.github.metavacua.rule11.render.xml.XmlNode;
import io.github.metavacua.rule11.render.xml.XmlText;
import io.github.metavacua.rule11.shared.Checks;

/**
 * The inline content of an element: text, and a {@code ref} for each datum that links to its source. The text of the spans is joined exactly as it is, so
 * the text of a {@code p} is the text of the sentence it was made from, with nothing added and nothing left out.
 */
final class Inline {

  private final LinkPolicy links;

  Inline(LinkPolicy links) {
    this.links = Objects.requireNonNull(links, "links");
  }

  /** The inline content of a sentence: the spans of its clauses, in order. */
  List<XmlNode> of(Sentence sentence) {
    List<Span> spans = new ArrayList<>();
    for (Clause clause : sentence.clauses()) clause.spans().forEach(spans::add);
    return of(spans);
  }

  /** The inline content of spans: adjacent text is one text node, and a datum with a link is a {@code ref} whose href the link policy gives. */
  List<XmlNode> of(List<? extends Span> spans) {
    List<XmlNode> nodes = new ArrayList<>();
    StringBuilder text = new StringBuilder();
    for (Span span : spans) {
      if (span instanceof Datum datum && datum.link().isPresent()) {
        flush(nodes, text);
        nodes.add(ref(datum, datum.link().orElseThrow()));
      } else {
        text.append(span.text());
      }
    }
    flush(nodes, text);
    return nodes;
  }

  private XmlElement ref(Datum datum, String link) {
    return XmlElement.of(AknTag.REF).attr("href", Checks.nonBlank(links.href(link), "the href of a link")).text(datum.text()).build();
  }

  private static void flush(List<XmlNode> nodes, StringBuilder text) {
    if (text.length() == 0) return;
    nodes.add(new XmlText(text.toString()));
    text.setLength(0);
  }
}
