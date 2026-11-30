package rule11;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import rule11.Rule11.*;

/**
 * Writes the certification as Akoma Ntoso 3.0 (OASIS LegalDocML) from the typed objects.
 * The FRBR and reference metadata block is carried over unchanged from the original file: it is not yet typed.
 * Inline links inside a contention's text are not carried (the text is); evidence links are regenerated from the evidence items.
 */
public final class AknWriter {
  private AknWriter() {}

  private static final String MATTER_DIR = "docs/court-record/matters/platform-tos-constitutional-limits/";

  static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
  static String escAttr(String s) { return esc(s).replace("\"", "&quot;"); }

  static String href(EvidenceItem e) {
    String s = e.source();
    return s.startsWith(MATTER_DIR) ? s.substring(MATTER_DIR.length()) : s;
  }

  static String label(EvidenceItem e) { return e.locator().isEmpty() ? e.description() : e.locator(); }

  public static String write(Paper<? extends Regime, ? extends State> p, Path originalAkn) throws java.io.IOException {
    String original = Files.readString(originalAkn, StandardCharsets.UTF_8);
    Matcher m = Pattern.compile("<meta>.*?</meta>", Pattern.DOTALL).matcher(original);
    if (!m.find()) throw new IllegalStateException("no meta block in the original");
    String meta = m.group();
    Header h = p.header();
    Body b = p.body();
    StringBuilder x = new StringBuilder();
    x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<akomaNtoso xmlns=\"http://docs.oasis-open.org/legaldocml/ns/akn/3.0\">\n  <doc name=\"rule-11-certification\">\n    ")
     .append(meta).append("\n    <preface>\n");
    x.append("      <p><docTitle>").append(esc(h.title())).append("</docTitle></p>\n");
    x.append("      <p><docProponent refersTo=\"#mclean\">").append(esc(h.proponent())).append("</docProponent></p>\n");
    x.append("      <p><docDate date=\"").append(h.date()).append("\">").append(h.date().format(DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH))).append("</docDate></p>\n");
    x.append("      <p>Matter: ").append(esc(h.matter())).append(". ").append(esc(h.provenanceNote())).append("</p>\n    </preface>\n    <mainBody>\n");

    x.append("      <section eId=\"rule11b1\">\n        <num>(b)(1)</num>\n        <heading>Purpose: not presented for any improper purpose</heading>\n")
     .append("        <paragraph eId=\"rule11b1_para_1\">\n          <num>1.</num>\n          <content>\n            <p>").append(esc(b.purpose().text())).append("</p>\n          </content>\n        </paragraph>\n      </section>\n");

    x.append("      <section eId=\"rule11b2\">\n        <num>(b)(2)</num>\n        <heading>Legal contentions: warranted by existing law, or by a nonfrivolous argument for extending, modifying or reversing it, or for establishing new law</heading>\n");
    for (LegalContention c : b.legal()) {
      String refersTo = "#extension-of-law";
      List<String> ws = new java.util.ArrayList<>();
      for (Warrant w : c.warrants()) {
        switch (w) {
          case ExistingLaw el -> ws.add("existing law");
          case NonfrivolousArgument na -> { ws.add(na.argument()); if (na.mode() == ArgumentMode.ESTABLISH_NEW_LAW) refersTo = "#new-law"; }
        }
      }
      String tail = ws.size() == 2 ? ws.get(0) + ", and " + ws.get(1) : ws.get(0);
      x.append("        <paragraph eId=\"rule11b2_para_").append(c.seq()).append("\" class=\"legal-contention\" refersTo=\"").append(refersTo).append("\">\n          <num>").append(c.seq()).append(".</num>\n          <heading>")
       .append(esc(c.heading())).append("</heading>\n          <content>\n            <p>").append(esc(c.text())).append(" Warrant: ").append(esc(tail)).append("</p>\n          </content>\n        </paragraph>\n");
    }
    x.append("      </section>\n");

    x.append("      <section eId=\"rule11b3\">\n        <num>(b)(3)</num>\n        <heading>Factual contentions: with evidentiary support or, if specifically so identified, likely to have it after a reasonable opportunity for further investigation or discovery</heading>\n");
    for (FactualContention f : b.facts()) {
      boolean evidenced = f.support() instanceof Evidenced;
      x.append("        <paragraph eId=\"rule11b3_para_").append(f.seq()).append("\" class=\"").append(evidenced ? "factual-contention" : "likely-evidentiary-support").append("\">\n          <num>").append(f.seq()).append(".</num>\n          <content>\n            <p>").append(esc(f.text()));
      StringBuilder blocks = new StringBuilder();
      switch (f.support()) {
        case Evidenced ev -> {
          x.append(" Source: ");
          boolean first = true;
          for (EvidenceLink l : ev.evidence()) {
            if (!first) x.append("; ");
            first = false;
            x.append("<ref href=\"").append(escAttr(href(l.item()))).append("\">").append(esc(label(l.item()))).append("</ref>");
            if (!l.derivation().isEmpty()) for (String q : l.derivation().split("\n")) blocks.append("            <block name=\"sql\">").append(esc(q.substring(q.indexOf("SELECT")))).append("</block>\n");
          }
          x.append(".");
        }
        case Anticipated an -> {
          Identification i = an.identifications().head();
          if (!i.sourceRef().isEmpty()) {
            x.append(" Source: ");
            if (i.sourceHref().isEmpty()) x.append(esc(i.sourceRef())); else x.append("<ref href=\"").append(escAttr(i.sourceHref())).append("\">").append(esc(i.sourceRef())).append("</ref>");
            x.append(".");
          }
        }
      }
      x.append("</p>\n").append(blocks).append("          </content>\n        </paragraph>\n");
    }
    x.append("      </section>\n");

    x.append("      <section eId=\"rule11b4\">\n        <num>(b)(4)</num>\n        <heading>Denials of factual contentions</heading>\n")
     .append("        <paragraph eId=\"rule11b4_para_1\">\n          <num>1.</num>\n          <content>\n            <p>").append(esc(b.denialsStatement())).append("</p>\n          </content>\n        </paragraph>\n      </section>\n");
    x.append("    </mainBody>\n  </doc>\n</akomaNtoso>\n");
    return x.toString();
  }
}
