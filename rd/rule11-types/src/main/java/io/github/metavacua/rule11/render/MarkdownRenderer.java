package io.github.metavacua.rule11.render;

import java.io.IOException;
import java.util.regex.Pattern;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.representations.DerivationSentence;
import io.github.metavacua.rule11.document.signature.SignaturePart;

/**
 * Markdown: headings for the parts, sections and subsections, and the sentences of each paragraph. A short unheaded paragraph, such as the identity, keeps its sentences on lines of their own.
 * The means by which a figure is derived (a query) is code: between backticks if it is one line, and a fenced block if it has several.
 */
public final class MarkdownRenderer implements Renderer {

  private static final Pattern BACKTICKS = Pattern.compile("`+");

  @Override public String extension() { return "md"; }

  @Override public void render(Document<? extends SignaturePart> document, Appendable out) throws IOException {
    for (Node top : document.children()) block(out, top, document);
  }

  private void block(Appendable out, Node node, Node parent) throws IOException {
    boolean numberOnly = node.level() == Level.PARAGRAPH && node.heading().map(this::isNumberOnly).orElse(false);
    if (node.heading().isPresent() && !numberOnly) out.append("#".repeat(headingLevel(node, parent))).append(' ').append(node.heading().get().text()).append("\n\n");
    boolean hardBreaks = node.heading().isEmpty() && node.sentences().size() > 1 && node.sentences().stream().allMatch(s -> s.text().length() <= 200);
    boolean first = true;
    for (Sentence s : node.sentences()) {
      if (numberOnly && first) out.append("**").append(node.heading().get().text()).append("** ");
      if (s instanceof DerivationSentence) code(out, s.text());
      else out.append(s.text());
      out.append(hardBreaks ? "  \n" : "\n\n");
      first = false;
    }
    if (hardBreaks) out.append('\n');
    for (Node c : node.children()) block(out, c, node);
  }

  /** Text as code. The backticks that mark it are more than any run of them in the text, so that nothing in the text can end it. */
  private static void code(Appendable out, String text) throws IOException {
    String ticks = "`".repeat(1 + BACKTICKS.matcher(text).results().mapToInt(r -> r.end() - r.start()).max().orElse(0));
    if (text.contains("\n")) {
      String fence = ticks.length() >= 3 ? ticks : "```";
      out.append(fence).append('\n').append(text).append('\n').append(fence);
    } else {
      String pad = text.startsWith("`") || text.endsWith("`") || (text.startsWith(" ") && text.endsWith(" ")) ? " " : "";
      out.append(ticks).append(pad).append(text).append(pad).append(ticks);
    }
  }

  private boolean isNumberOnly(Heading h) { return h.spans().size() == 1 && h.numeral().isPresent() && h.numeral().map(Numeral::text).orElse("").endsWith("."); }

  private int headingLevel(Node node, Node parent) {
    return switch (node.level()) {
      case DOCUMENT -> 1;
      case PART -> 2;
      case SECTION -> node.id().equals("identity") ? 1 : 3;
      case SUBSECTION -> 4;
      case PARAGRAPH -> parent.level() == Level.SUBSECTION ? 5 : 4;
    };
  }
}
