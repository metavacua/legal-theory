package rule11;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import rule11.Rule11.*;

/**
 * Generates an essay from the typed objects.
 *
 * The node vocabulary is CLOSED: a Heading, a Para of a stated Kind, or a list of Items. Every statement of fact or law
 * in the output is a contention's own text, copied unchanged from its typed object; every other sentence is a template
 * filled from the structure of the record (counts, numbers, names of kinds). Each node carries the ids of the objects it
 * was made from, so that nothing enters the output without a source. The generator never judges, certifies or signs.
 */
public final class Essay {
  private Essay() {}

  public enum Kind { CONTENTION, SUPPORT, WARRANT, AUTHORITIES, RELIANCE, IDENTIFICATION, STRUCTURE, REPRESENTATION, PURPOSE, DENIALS, REFERENCE, NOTE, PROVENANCE }
  public enum Mode { ESSAY, CERTIFICATION }

  public sealed interface Node permits Heading, Para, Items {}
  public record Heading(int level, String text, List<String> sources) implements Node {}
  public record Para(Kind kind, String text, List<String> sources) implements Node {}
  public record Items(Kind kind, List<String> items, List<String> sources) implements Node {}

  public record Request(Mode mode, Set<String> topics) {
    public static Request essay() { return new Request(Mode.ESSAY, Set.of()); }
    public static Request essayOn(String... topics) { return new Request(Mode.ESSAY, Set.of(topics)); }
    public static Request certification() { return new Request(Mode.CERTIFICATION, Set.of()); }
  }

  /** Labels of the topics assigned in the typed record (headings only: they assert nothing). */
  private static final Map<String, String> TOPIC_LABEL = Map.of(
      "restraint", "The contractual restraint",
      "disclosure", "What the developer has said about its safeguards",
      "record", "What the author's own record shows",
      "testing", "The author's testing",
      "relationship", "The relationship between the parties");

  private static final String[] NUM = {"no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
      "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty"};

  static String words(int n) { return n >= 0 && n < NUM.length ? NUM[n] : Integer.toString(n); }
  static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
  static String low(String s) { return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1); }
  static String plural(int n, String one, String many) { return n == 1 ? one : many; }
  /** A description used inside a sentence: a leading 'The ' becomes 'the '. */
  static String runIn(String s) { return s.startsWith("The ") ? "t" + s.substring(1) : s; }

  /** Items joined with commas, or with semicolons when an item itself contains a comma. */
  static String list(List<String> parts) {
    if (parts.size() <= 1) return String.join("", parts);
    boolean semi = parts.stream().anyMatch(x -> x.contains(","));
    String sep = semi ? "; " : ", ";
    return String.join(sep, parts.subList(0, parts.size() - 1)) + (semi ? "; and " : " and ") + parts.get(parts.size() - 1);
  }
  static String strip(String s) { return s.endsWith(".") ? s.substring(0, s.length() - 1) : s; }
  static String shortHash(String h) { return h == null ? "" : h.substring(0, 8) + "…"; }
  static String date(java.time.LocalDate d) { return d.format(DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH)); }

  static String join(List<String> parts, String last) {
    if (parts.size() <= 1) return String.join("", parts);
    return String.join(", ", parts.subList(0, parts.size() - 1)) + " " + last + " " + parts.get(parts.size() - 1);
  }

  /** How an evidence item is named in running text. */
  static String cite(EvidenceLink l) {
    EvidenceItem e = l.item();
    StringBuilder b = new StringBuilder(runIn(e.description()));
    switch (e.kind()) {
      case WEB_PAGE -> { if (e.retrieved() != null) b.append(" (read on ").append(e.retrieved()).append(")"); }
      case DOCUMENT_EXCERPTS -> { if (e.sha256() != null) b.append(" (from the PDF saved on ").append(e.retrieved()).append(", SHA-256 ").append(shortHash(e.sha256())).append(")"); }
      case RECORD_ARCHIVE -> { if (e.sha256() != null) b.append(" (SHA-256 ").append(shortHash(e.sha256())).append(")"); }
      default -> {}
    }
    return b.toString();
  }

  // =============================================================================================
  // Composition
  // =============================================================================================

  public static List<Node> compose(Paper<? extends Regime, ? extends State> p, Request req) {
    return req.mode() == Mode.CERTIFICATION ? certification(p) : essay(p, req);
  }

  private static String thesis(Header h) {
    int i = h.title().indexOf(": ");
    return i >= 0 ? h.title().substring(i + 2) : h.title();
  }

  private static String numberList(List<FactualContention> facts, Map<String, EdgeBasis> basis) {
    List<String> parts = new ArrayList<>();
    for (FactualContention f : facts) parts.add(f.seq() + (basis.get(f.id()) == EdgeBasis.PROPOSED ? "†" : ""));
    String label = facts.size() == 1 ? "Fact " : "Facts ";
    return label + join(parts, "and");
  }

  private static List<Node> essay(Paper<? extends Regime, ? extends State> p, Request req) {
    Header h = p.header();
    Body b = p.body();
    Wording w = p.regime().wording();
    boolean all = req.topics().isEmpty();
    List<FactualContention> facts = b.facts().stream().filter(f -> all || req.topics().contains(f.topic())).toList();
    Set<String> factIds = facts.stream().map(FactualContention::id).collect(Collectors.toSet());
    List<LegalContention> legal = b.legal().stream().filter(c -> all || b.edges().stream().anyMatch(e -> e.legalId().equals(c.id()) && factIds.contains(e.factId()))).toList();
    List<FactualContention> supported = facts.stream().filter(f -> f.support() instanceof Evidenced).toList();
    List<FactualContention> anticipated = facts.stream().filter(f -> f.support() instanceof Anticipated).toList();
    boolean anyProposed = false;

    List<Node> n = new ArrayList<>();
    String title = cap(thesis(h)) + (all ? "" : " (a selection: " + String.join(", ", new java.util.TreeSet<>(req.topics())) + ")");
    n.add(new Heading(1, title, List.of(h.id())));
    n.add(new Para(Kind.PROVENANCE, "A statement of position by " + h.proponent() + ", in the matter " + h.matter() + ", dated " + date(h.date()) + ". "
        + "Every statement of fact and of law below is the author's own wording, taken unchanged from the typed record of the matter; the surrounding connective text is generated from the structure of that record. "
        + (h.provenanceNote().isEmpty() ? "" : "Provenance of the source text: " + h.provenanceNote()), List.of(h.id())));

    // ---- Introduction
    n.add(new Heading(2, "Introduction", List.of("structure")));
    n.add(new Para(Kind.STRUCTURE, "The position this essay states is that " + thesis(h) + ".", List.of(h.id())));
    n.add(new Para(Kind.STRUCTURE, (all ? "The essay rests on " : "This selection from the record sets out ") + words(facts.size()) + " factual " + plural(facts.size(), "contention", "contentions")
        + " and " + words(legal.size()) + " legal " + plural(legal.size(), "contention", "contentions") + ". "
        + "Part I states the " + words(supported.size()) + " factual " + plural(supported.size(), "contention", "contentions") + " that already " + plural(supported.size(), "has", "have") + " support, each followed by that support. "
        + "Part II states the legal contentions, each followed by its warrant, the authorities it names, and the facts it relies on. "
        + (anticipated.isEmpty() ? "" : "Part III sets out the " + words(anticipated.size()) + " " + plural(anticipated.size(), "contention", "contentions") + " whose support the author has specifically identified as likely to be obtained through further investigation or discovery. ")
        + "Part IV sets out what Rule 11(b) of the Federal Rules of Civil Procedure asks of a paper of this kind. The sources are listed at the end.",
        facts.stream().map(FactualContention::id).collect(Collectors.toList())));

    // ---- Part I: the facts
    n.add(new Heading(2, "I. The facts", List.of("structure")));
    Map<String, List<FactualContention>> byTopic = new LinkedHashMap<>();
    for (FactualContention f : supported) byTopic.computeIfAbsent(f.topic(), k -> new ArrayList<>()).add(f);
    List<EvidenceItem> usedEvidence = new ArrayList<>();
    for (var entry : byTopic.entrySet()) {
      n.add(new Heading(3, TOPIC_LABEL.getOrDefault(entry.getKey(), cap(entry.getKey())), List.of("topic:" + entry.getKey())));
      for (FactualContention f : entry.getValue()) {
        Evidenced ev = (Evidenced) f.support();
        n.add(new Para(Kind.CONTENTION, f.seq() + ". " + f.text(), List.of(f.id())));
        List<String> cites = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        boolean derived = false;
        for (EvidenceLink l : ev.evidence()) {
          cites.add(cite(l));
          if (!usedEvidence.contains(l.item())) usedEvidence.add(l.item());
          keys.add("E" + (usedEvidence.indexOf(l.item()) + 1));
          if (!l.derivation().isEmpty()) derived = true;
        }
        n.add(new Para(Kind.SUPPORT, "Support: " + list(cites) + (derived ? "; the queries from which the figures are derived are given under Sources" : "") + " [" + String.join(", ", keys) + "].",
            List.of(f.id())));
      }
    }

    // ---- Part II: the law
    n.add(new Heading(2, "II. The law", List.of("structure")));
    n.add(new Para(Kind.STRUCTURE, "Each legal contention is stated in the author's words and followed by its warrant, as Rule 11(b)(2) distinguishes them: existing law, or a nonfrivolous argument for extending, modifying or reversing existing law or for establishing new law. "
        + "Where the typed record links a contention to the facts it relies on, the link is given; facts are numbered as in Parts I and III, and a dagger (\u2020) marks a link proposed when the text was typed (see the notes at the end).",
        legal.stream().map(LegalContention::id).collect(Collectors.toList())));
    Map<String, FactualContention> factById = new LinkedHashMap<>();
    for (FactualContention f : b.facts()) factById.put(f.id(), f);
    Set<Authority> usedAuthorities = new LinkedHashSet<>();
    for (LegalContention c : legal) {
      n.add(new Heading(3, c.seq() + ". " + c.heading(), List.of(c.id())));
      n.add(new Para(Kind.CONTENTION, c.text(), List.of(c.id())));
      List<String> ws = new ArrayList<>();
      List<Authority> named = new ArrayList<>();
      for (Warrant wt : c.warrants()) {
        switch (wt) {
          case ExistingLaw el -> { List<String> cs = new ArrayList<>(); for (Authority a : el.authorities()) { cs.add(a.citation()); named.add(a); } ws.add("existing law (" + join(cs, "and") + ")"); }
          case NonfrivolousArgument na -> { ws.add(na.argument()); named.addAll(na.anchors()); }
        }
      }
      n.add(new Para(Kind.WARRANT, "Warrant: " + cap(join(ws, "and").replaceAll("\\s+", " ")) + (ws.get(ws.size() - 1).endsWith(".") ? "" : "."), List.of(c.id())));
      List<String> authCites = new ArrayList<>();
      for (Authority a : named) if (usedAuthorities.add(a)) authCites.add(a.citation()); else authCites.add(a.citation());
      if (!named.isEmpty()) n.add(new Para(Kind.AUTHORITIES, "Authorities named: " + join(authCites.stream().distinct().toList(), "and") + ".", List.of(c.id())));
      List<FactualContention> relied = new ArrayList<>();
      Map<String, EdgeBasis> basis = new LinkedHashMap<>();
      for (SupportsEdge e : b.edges()) if (e.legalId().equals(c.id()) && (all || factIds.contains(e.factId()))) { relied.add(factById.get(e.factId())); basis.put(e.factId(), e.basis()); }
      relied.sort(java.util.Comparator.comparingInt(FactualContention::seq));
      if (!relied.isEmpty()) {
        if (basis.containsValue(EdgeBasis.PROPOSED)) anyProposed = true;
        n.add(new Para(Kind.RELIANCE, "Facts relied on: " + numberList(relied, basis) + ".", relied.stream().map(FactualContention::id).collect(Collectors.toList())));
      }
      for (Authority a : named) usedAuthorities.add(a);
    }

    // ---- Part III: what remains to be established
    if (!anticipated.isEmpty()) {
      n.add(new Heading(2, "III. What remains to be established", List.of("structure")));
      n.add(new Para(Kind.STRUCTURE, "Rule 11(b)(3) allows a factual contention that does not yet have evidentiary support if it is specifically so identified as likely to have evidentiary support after a reasonable opportunity for further investigation or discovery. The following contentions are identified in that way.",
          anticipated.stream().map(FactualContention::id).collect(Collectors.toList())));
      for (FactualContention f : anticipated) {
        Anticipated a = (Anticipated) f.support();
        n.add(new Para(Kind.CONTENTION, f.seq() + ". " + f.text(), List.of(f.id())));
        boolean vague = false; List<String> refs = new ArrayList<>();
        for (Identification i : a.identifications()) { if (!i.isFullySpecific()) vague = true; if (!i.sourceRef().isEmpty() && !refs.contains(i.sourceRef())) refs.add(i.sourceRef()); }
        String line = "";
        if (!refs.isEmpty()) line += "The source cited for this identification: " + join(refs, "and") + ". ";
        if (vague) line += "The record does not yet state why support is likely, or by what means it will be obtained.";
        if (!line.isBlank()) n.add(new Para(Kind.IDENTIFICATION, line.trim(), List.of(f.id())));
      }
    }

    // ---- Part IV: the representations
    n.add(new Heading(2, "IV. The representations Rule 11(b) attaches to a paper of this kind", List.of("structure")));
    n.add(new Para(Kind.REPRESENTATION, "Rule 11(b) provides that, " + low(w.lead()), List.of("regime:" + p.regime().id())));
    n.add(new Items(Kind.REPRESENTATION, List.of("(1) " + w.purpose(), "(2) " + w.legal(), "(3) " + w.factual(), "(4) " + w.denials()), List.of("regime:" + p.regime().id())));
    n.add(new Para(Kind.STRUCTURE, "This essay is arranged so that each representation can be read against the contentions it concerns. As to (b)(1), the author's declared purpose is as follows.", List.of(h.id())));
    n.add(new Para(Kind.PURPOSE, b.purpose().text(), List.of(h.id())));
    n.add(new Para(Kind.STRUCTURE, "As to (b)(2), each of the " + words(legal.size()) + " legal " + plural(legal.size(), "contention", "contentions") + " in Part II carries a warrant. "
        + "As to (b)(3), each of the " + words(supported.size()) + " factual " + plural(supported.size(), "contention", "contentions") + " in Part I carries its support"
        + (anticipated.isEmpty() ? "." : ", and each of the " + words(anticipated.size()) + " in Part III is identified as likely to have support after further investigation or discovery."),
        facts.stream().map(FactualContention::id).collect(Collectors.toList())));
    if (!b.denialsStatement().isEmpty()) {
      n.add(new Para(Kind.STRUCTURE, "As to (b)(4), the author states:", List.of(h.id())));
      n.add(new Para(Kind.DENIALS, b.denialsStatement(), List.of(h.id())));
    }
    n.add(new Para(Kind.STRUCTURE, "This text is unsigned. Rule 11(a) requires that a paper be signed “" + Outline.phrase("a.s1.signed").replaceFirst("^must be signed by ", "by ") + "—" + Outline.phrase("a.s1.unrep") + "”, and that it state the signer's address, e-mail address and telephone number. The certification in Rule 11(b) is made by that signer, by the act of presenting a signed paper; nothing in this essay performs that act.",
        List.of(h.id())));

    // ---- Sources
    n.add(new Heading(2, "Sources", List.of("structure")));
    n.add(new Heading(3, "Evidence", List.of("structure")));
    List<String> evItems = new ArrayList<>();
    int k = 0;
    for (EvidenceItem e : usedEvidence) {
      StringBuilder s = new StringBuilder("E" + (++k) + ". " + cap(e.description()) + ". Source: " + e.source());
      if (!e.locator().isEmpty()) s.append("; locator: ").append(e.locator());
      if (e.retrieved() != null) s.append("; date: ").append(e.retrieved());
      if (e.sha256() != null) s.append("; SHA-256 ").append(e.sha256());
      s.append(e.heldInRepository() ? "; held in this repository" : "; not held in this repository");
      evItems.add(s.toString());
    }
    n.add(new Items(Kind.REFERENCE, evItems, usedEvidence.stream().map(EvidenceItem::id).collect(Collectors.toList())));
    List<String> queries = new ArrayList<>();
    for (FactualContention f : supported) for (EvidenceLink l : ((Evidenced) f.support()).evidence()) if (!l.derivation().isEmpty())
      for (String q : l.derivation().split("\n")) queries.add("Fact " + f.seq() + ", cited with " + runIn(l.item().description()) + ":\u0000" + q.substring(q.indexOf("SELECT")));
    if (!queries.isEmpty()) {
      n.add(new Heading(3, "Queries", List.of("structure")));
      n.add(new Para(Kind.NOTE, "The source states these queries but does not state which database each runs against.", List.of("queries")));
      n.add(new Items(Kind.REFERENCE, queries, List.of("queries")));
    }
    if (!usedAuthorities.isEmpty()) {
      n.add(new Heading(3, "Authorities", List.of("structure")));
      List<String> au = new ArrayList<>(); int j = 0;
      for (Authority a : usedAuthorities) au.add("A" + (++j) + ". " + cap(a.citation()) + (a.url() == null ? "" : " (" + a.url() + ")") + ". Treatment: not recorded.");
      n.add(new Items(Kind.REFERENCE, au, usedAuthorities.stream().map(Authority::id).collect(Collectors.toList())));
    }

    // ---- Notes on the typing of the record
    n.add(new Heading(2, "Notes on the typing of this record", List.of("structure")));
    List<String> notes = new ArrayList<>();
    if (anyProposed) notes.add("A dagger (†) marks a link between a legal contention and a fact that the author's text does not itself state. It was proposed when the text was typed and awaits the author's confirmation; links without a dagger come from sources the two paragraphs share.");
    long vague = anticipated.stream().flatMap(f -> ((Anticipated) f.support()).identifications().toList().stream()).filter(i -> !i.isFullySpecific()).count();
    if (vague > 0) notes.add("The record holds " + words((int) vague) + " " + plural((int) vague, "identification", "identifications") + " that state neither why support is likely nor how it will be obtained; the source does not say, and the record says so rather than supplying an answer.");
    notes.add("The record shows which sources a contention cites. It does not check that a cited source says what the contention says, that an authority is good law, or that a contention is true; those remain for the reader and for the signer's own inquiry.");
    n.add(new Items(Kind.NOTE, notes, List.of("structure")));
    return n;
  }

  /** The paper in the order of Rule 11(b): purpose, legal contentions, factual contentions, denials. */
  private static List<Node> certification(Paper<? extends Regime, ? extends State> p) {
    Header h = p.header();
    Body b = p.body();
    Wording w = p.regime().wording();
    List<Node> n = new ArrayList<>();
    n.add(new Heading(1, h.title(), List.of(h.id())));
    n.add(new Para(Kind.PROVENANCE, h.proponent() + ". " + date(h.date()) + ". Matter: " + h.matter() + ". " + h.provenanceNote(), List.of(h.id())));
    n.add(new Para(Kind.REPRESENTATION, "Rule 11(b): " + w.lead(), List.of("regime:" + p.regime().id())));
    n.add(new Heading(2, "(b)(1) Purpose: " + strip(w.purpose()).replaceFirst("^it is not being presented for any improper purpose,.*", "not presented for any improper purpose"), List.of("structure")));
    n.add(new Para(Kind.PURPOSE, b.purpose().text(), List.of(h.id())));
    n.add(new Heading(2, "(b)(2) Legal contentions: warranted by existing law, or by a nonfrivolous argument for extending, modifying or reversing it, or for establishing new law", List.of("structure")));
    for (LegalContention c : b.legal()) {
      n.add(new Heading(3, c.seq() + ". " + c.heading(), List.of(c.id())));
      n.add(new Para(Kind.CONTENTION, c.text(), List.of(c.id())));
      List<String> ws = new ArrayList<>();
      for (Warrant wt : c.warrants()) switch (wt) {
        case ExistingLaw el -> ws.add("existing law (" + join(el.authorities().toList().stream().map(Authority::citation).toList(), "and") + ")");
        case NonfrivolousArgument na -> ws.add(na.argument());
      }
      n.add(new Para(Kind.WARRANT, "Warrant: " + cap(join(ws, "and")) + (ws.get(ws.size() - 1).endsWith(".") ? "" : "."), List.of(c.id())));
    }
    n.add(new Heading(2, "(b)(3) Factual contentions: with evidentiary support or, if specifically so identified, likely to have it after further investigation or discovery", List.of("structure")));
    for (FactualContention f : b.facts()) {
      n.add(new Para(Kind.CONTENTION, f.seq() + ". " + f.text(), List.of(f.id())));
      switch (f.support()) {
        case Evidenced ev -> n.add(new Para(Kind.SUPPORT, "Support: " + join(ev.evidence().toList().stream().map(Essay::cite).toList(), "and") + ".", List.of(f.id())));
        case Anticipated an -> n.add(new Para(Kind.IDENTIFICATION, "Identified as likely to have evidentiary support after a reasonable opportunity for further investigation or discovery"
            + (an.identifications().head().sourceRef().isEmpty() ? "." : " (source cited: " + an.identifications().head().sourceRef() + ")."), List.of(f.id())));
      }
    }
    n.add(new Heading(2, "(b)(4) Denials of factual contentions", List.of("structure")));
    n.add(new Para(Kind.DENIALS, b.denialsStatement(), List.of(h.id())));
    return n;
  }

  // =============================================================================================
  // Rendering
  // =============================================================================================

  public static String markdown(List<Node> nodes) {
    StringBuilder sb = new StringBuilder();
    for (Node nd : nodes) {
      switch (nd) {
        case Heading hd -> sb.append("#".repeat(hd.level())).append(' ').append(hd.text()).append("\n\n");
        case Para pa -> {
          String t = pa.text();
          if (pa.kind() == Kind.CONTENTION && t.matches("^\\d+\\. .*")) t = "**" + t.substring(0, t.indexOf('.') + 1) + "**" + t.substring(t.indexOf('.') + 1);
          if (pa.kind() == Kind.SUPPORT || pa.kind() == Kind.WARRANT || pa.kind() == Kind.AUTHORITIES || pa.kind() == Kind.RELIANCE || pa.kind() == Kind.IDENTIFICATION) {
            int i = t.indexOf(": ");
            if (i > 0 && i < 40 && pa.kind() != Kind.IDENTIFICATION) t = "*" + t.substring(0, i + 1) + "*" + t.substring(i + 1);
          }
          if (pa.kind() == Kind.PURPOSE || pa.kind() == Kind.DENIALS) t = "> " + t;
          if (pa.kind() == Kind.SUPPORT || pa.kind() == Kind.WARRANT || pa.kind() == Kind.AUTHORITIES || pa.kind() == Kind.RELIANCE || pa.kind() == Kind.IDENTIFICATION) t = "&nbsp;&nbsp;&nbsp;&nbsp;" + t;
          sb.append(t).append("\n\n");
        }
        case Items it -> {
          boolean code = it.sources().contains("queries");
          for (String s : it.items()) {
            if (code && s.contains("\u0000")) {
              String[] hq = s.split("\u0000", 2);
              sb.append("- ").append(hq[0]).append("\n\n  ```sql\n  ").append(hq[1]).append("\n  ```\n");
            } else sb.append("- ").append(s).append("\n");
          }
          sb.append("\n");
        }
      }
    }
    return sb.toString();
  }

  private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }

  /** XHTML5 in its XML serialisation; every node carries its source ids in data-source. */
  public static String xhtml(List<Node> nodes) {
    String title = nodes.stream().filter(x -> x instanceof Heading h && h.level() == 1).map(x -> ((Heading) x).text()).findFirst().orElse("Essay");
    StringBuilder sb = new StringBuilder();
    sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<!DOCTYPE html>\n<html xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"en\" xml:lang=\"en\">\n<head>\n<meta charset=\"utf-8\"/>\n<title>")
      .append(esc(title)).append("</title>\n<style>body{font-family:Georgia,serif;max-width:44em;margin:2em auto;padding:0 1em;line-height:1.55;color:#1a1a1a;background:#fdfdfb}")
      .append("h1{font-size:1.7em;line-height:1.2}h2{margin-top:2em;border-bottom:1px solid #ccc;padding-bottom:.2em}p.support,p.warrant,p.authorities,p.reliance,p.identification{margin-left:2em;font-size:.95em;color:#333}")
      .append("p.provenance{font-style:italic;color:#444}blockquote{margin:1em 2em;padding-left:1em;border-left:3px solid #bbb}pre{white-space:pre-wrap;background:#f3f3f0;padding:.6em;font-size:.85em}</style>\n</head>\n<body>\n");
    for (Node nd : nodes) {
      switch (nd) {
        case Heading hd -> sb.append("<h").append(hd.level()).append(" data-source=\"").append(esc(String.join(" ", hd.sources()))).append("\">").append(esc(hd.text())).append("</h").append(hd.level()).append(">\n");
        case Para pa -> {
          String cls = pa.kind().name().toLowerCase(Locale.ROOT);
          String src = esc(String.join(" ", pa.sources()));
          if (pa.kind() == Kind.PURPOSE || pa.kind() == Kind.DENIALS) sb.append("<blockquote data-source=\"").append(src).append("\"><p>").append(esc(pa.text())).append("</p></blockquote>\n");
          else sb.append("<p class=\"").append(cls).append("\" data-source=\"").append(src).append("\">").append(esc(pa.text())).append("</p>\n");
        }
        case Items it -> {
          boolean code = it.sources().contains("queries");
          sb.append("<ul class=\"").append(it.kind().name().toLowerCase(Locale.ROOT)).append("\" data-source=\"").append(esc(String.join(" ", it.sources()))).append("\">\n");
          for (String s : it.items()) {
            if (code && s.contains("\u0000")) {
              String[] hq = s.split("\u0000", 2);
              sb.append("<li>").append(esc(hq[0])).append("<pre>").append(esc(hq[1])).append("</pre></li>\n");
            } else sb.append("<li>").append(esc(s)).append("</li>\n");
          }
          sb.append("</ul>\n");
        }
      }
    }
    return sb.append("</body>\n</html>\n").toString();
  }

  /** A tab-separated provenance table: node index, kind, sources, first 70 characters. */
  public static String provenance(List<Node> nodes) {
    StringBuilder sb = new StringBuilder("index\tnode\tkind\tsources\ttext\n");
    int i = 0;
    for (Node nd : nodes) {
      i++;
      switch (nd) {
        case Heading hd -> sb.append(i).append("\theading\t").append(hd.level()).append('\t').append(String.join(" ", hd.sources())).append('\t').append(hd.text(), 0, Math.min(70, hd.text().length())).append('\n');
        case Para pa -> sb.append(i).append("\tpara\t").append(pa.kind()).append('\t').append(String.join(" ", pa.sources())).append('\t').append(pa.text(), 0, Math.min(70, pa.text().length())).append('\n');
        case Items it -> sb.append(i).append("\titems\t").append(it.kind()).append('\t').append(String.join(" ", it.sources())).append('\t').append(it.items().size()).append(" items\n");
      }
    }
    return sb.toString();
  }
}
