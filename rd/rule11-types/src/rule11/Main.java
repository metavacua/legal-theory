package rule11;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import rule11.Essay.*;
import rule11.Rule11.*;

/** Loads the typed paper from the database, generates the essays, and checks the output against the typed objects. */
public final class Main {
  private Main() {}

  public static void main(String[] args) throws Exception {
    Path db = Path.of(args[0]);
    Path out = Path.of(args[1]);
    Files.createDirectories(out);
    List<String> report = new ArrayList<>();
    boolean ok = true;
    try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db)) {
      try (Statement st = c.createStatement()) { st.execute("PRAGMA foreign_keys = ON"); }
      List<String> v = Store.violations(c);
      report.add((v.isEmpty() ? "PASS" : "FAIL") + "  database: v_violation is " + (v.isEmpty() ? "empty" : v.toString()));
      ok &= v.isEmpty();

      Paper<? extends Regime, Unsigned> paper = Store.load(c, "P1");
      report.add("PASS  Java: the paper was constructed from the rows (" + paper.body().legal().size() + " legal, " + paper.body().facts().size()
          + " factual contentions, " + paper.body().edges().size() + " links) under regime " + paper.regime().id() + "; every constructor invariant held");

      if (args.length > 2) {
        Files.writeString(out.resolve("certification.akn.xml"), AknWriter.write(paper, Path.of(args[2])), StandardCharsets.UTF_8);
        report.add("PASS  Akoma Ntoso written from the typed objects: certification.akn.xml");
      }
      record Out(String file, Request req) {}
      List<Out> outs = List.of(new Out("essay", Request.essay()), new Out("essay-on-the-record", Request.essayOn("record")),
          new Out("essay-on-the-restraint-and-disclosure", Request.essayOn("restraint", "disclosure")), new Out("certification", Request.certification()));
      for (Out o : outs) {
        List<Node> nodes = Essay.compose(paper, o.req());
        Files.writeString(out.resolve(o.file() + ".md"), Essay.markdown(nodes), StandardCharsets.UTF_8);
        Files.writeString(out.resolve(o.file() + ".xhtml"), Essay.xhtml(nodes), StandardCharsets.UTF_8);
        Files.writeString(out.resolve(o.file() + ".provenance.tsv"), Essay.provenance(nodes), StandardCharsets.UTF_8);
        for (String r : check(paper, nodes, o.req(), o.file())) { report.add(r); ok &= r.startsWith("PASS"); }
      }
    }
    report.add(ok ? "ALL CHECKS PASSED" : "SOME CHECKS FAILED");
    Files.writeString(out.resolve("checks.txt"), String.join("\n", report) + "\n", StandardCharsets.UTF_8);
    System.out.println(String.join("\n", report));
    if (!ok) System.exit(1);
  }

  /** Output-versus-object checks: every contention text is verbatim, every contention appears once, support is rendered, every node has a source. */
  static List<String> check(Paper<? extends Regime, ? extends State> p, List<Node> nodes, Request req, String name) {
    List<String> r = new ArrayList<>();
    Body b = p.body();
    Map<String, String> verbatim = new HashMap<>();
    for (LegalContention c : b.legal()) verbatim.put(c.id(), c.text());
    for (FactualContention f : b.facts()) verbatim.put(f.id(), f.seq() + ". " + f.text());
    Map<String, Integer> seen = new HashMap<>();
    List<String> bad = new ArrayList<>();
    for (Node n : nodes) {
      if (n instanceof Para pa && pa.kind() == Kind.CONTENTION) {
        String id = pa.sources().get(0);
        seen.merge(id, 1, Integer::sum);
        String expected = verbatim.get(id);
        if (!pa.text().equals(expected) && !pa.text().equals(b.legal().stream().filter(c -> c.id().equals(id)).map(LegalContention::text).findFirst().orElse("\u0000"))) bad.add(id);
      }
      if (n instanceof Para pa && pa.kind() == Kind.PURPOSE && !pa.text().equals(b.purpose().text())) bad.add("purpose");
      if (n instanceof Para pa && pa.kind() == Kind.DENIALS && !pa.text().equals(b.denialsStatement())) bad.add("denials");
    }
    r.add((bad.isEmpty() ? "PASS" : "FAIL") + "  " + name + ": every contention, the purpose and the denials statement appear verbatim as stored" + (bad.isEmpty() ? "" : " (differences: " + bad + ")"));

    List<String> expectedIds = new ArrayList<>();
    boolean all = req.topics().isEmpty() || req.mode() == Mode.CERTIFICATION;
    for (FactualContention f : b.facts()) if (all || req.topics().contains(f.topic())) expectedIds.add(f.id());
    if (all) for (LegalContention c : b.legal()) expectedIds.add(c.id());
    else for (LegalContention c : b.legal()) if (seen.containsKey(c.id())) expectedIds.add(c.id());
    List<String> wrongCount = expectedIds.stream().filter(id -> seen.getOrDefault(id, 0) != 1).collect(Collectors.toList());
    r.add((wrongCount.isEmpty() ? "PASS" : "FAIL") + "  " + name + ": each selected contention appears exactly once (" + expectedIds.size() + " selected)" + (wrongCount.isEmpty() ? "" : " (not once: " + wrongCount + ")"));

    List<String> unsupported = new ArrayList<>();
    for (int i = 0; i < nodes.size(); i++) {
      if (nodes.get(i) instanceof Para pa && pa.kind() == Kind.CONTENTION && verbatim.containsKey(pa.sources().get(0))) {
        String id = pa.sources().get(0);
        FactualContention f = b.facts().stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
        if (f == null) continue;
        if (f.support() instanceof Evidenced ev) {
          boolean found = false;
          for (int j = i + 1; j < Math.min(nodes.size(), i + 3); j++)
            if (nodes.get(j) instanceof Para s && s.kind() == Kind.SUPPORT && s.sources().contains(id) && ev.evidence().toList().stream().allMatch(l -> s.text().contains(l.item().description()))) found = true;
          if (!found) unsupported.add(id);
        }
      }
    }
    r.add((unsupported.isEmpty() ? "PASS" : "FAIL") + "  " + name + ": every evidenced factual contention is followed by a support line naming each of its evidence items" + (unsupported.isEmpty() ? "" : " (missing: " + unsupported + ")"));

    List<String> noSource = new ArrayList<>();
    for (Node n : nodes) {
      List<String> s = switch (n) { case Heading h -> h.sources(); case Para pa -> pa.sources(); case Items it -> it.sources(); };
      if (s.isEmpty() || s.stream().anyMatch(String::isBlank)) noSource.add(n.toString().substring(0, Math.min(40, n.toString().length())));
    }
    r.add((noSource.isEmpty() ? "PASS" : "FAIL") + "  " + name + ": every node of the output names the objects it was made from");

    String all2 = Essay.markdown(nodes);
    boolean placeholder = Pattern.compile("(?i)\\bnull\\b|TODO|\\{\\w*\\}|\\?\\?|%s|\\bOptional\\[").matcher(all2).find();
    r.add((placeholder ? "FAIL" : "PASS") + "  " + name + ": no placeholder or template residue in the text");

    List<String> badRef = new ArrayList<>();
    var m = Pattern.compile("Facts? ([0-9†, and]+)").matcher(all2);
    while (m.find()) for (String t : m.group(1).split("[^0-9]+")) if (!t.isEmpty() && b.facts().stream().noneMatch(f -> f.seq() == Integer.parseInt(t))) badRef.add(t);
    r.add((badRef.isEmpty() ? "PASS" : "FAIL") + "  " + name + ": every 'Fact N' cross-reference names an existing factual contention");
    return r;
  }
}
