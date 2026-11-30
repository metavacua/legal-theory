package rule11;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import rule11.Rule11.*;

/**
 * Differential test: the same seeded defects are applied to the relational instantiation and to the Java objects,
 * and the verdicts must agree. A defect is REJECTED if the database refuses the statement or its violation views are
 * non-empty, or if the Java loader or a constructor throws.
 */
public final class Differential {
  private Differential() {}

  record Case(String id, String what, String[] sql, BooleanSupplier javaRejectsDirectly, boolean expectRejected) {}

  public static void main(String[] args) throws Exception {
    Path db = Path.of(args[0]);
    Path tmp = Files.createTempDirectory("rule11-diff");
    Paper<? extends Regime, Unsigned> base;
    try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db)) { base = Store.load(c, "P1"); }
    Header h = base.header();
    Body body = base.body();

    List<Case> cases = List.of(
        new Case("M0", "control: a valid new factual contention with evidence",
            new String[] {"INSERT INTO factual_contention VALUES ('x1','P1',12,'testing','A further fact.')", "INSERT INTO fact_evidence VALUES ('x1','EV-E1-F3-17','')"}, null, false),
        new Case("M1", "(b)(3): a factual contention with neither evidence nor a specific identification",
            new String[] {"INSERT INTO factual_contention VALUES ('x1','P1',12,'testing','A bare assertion.')"}, null, true),
        new Case("M2", "(b)(2): a legal contention whose warrants are deleted",
            new String[] {"DELETE FROM warrant_authority WHERE warrant_id IN (SELECT id FROM warrant WHERE legal_contention_id='rule11b2_para_4')", "DELETE FROM warrant WHERE legal_contention_id='rule11b2_para_4'"}, null, true),
        new Case("M3", "(b)(2): an existing-law warrant stripped of its authority",
            new String[] {"DELETE FROM warrant_authority WHERE warrant_id IN (SELECT id FROM warrant WHERE legal_contention_id='rule11b2_para_2' AND kind='EXISTING_LAW')"}, null, true),
        new Case("M4", "(b)(3): an identification with a blank 'what'",
            new String[] {"INSERT INTO factual_contention VALUES ('x1','P1',12,'testing','A fact.')", "INSERT INTO identification (fact_id, what, why_likely, plan) VALUES ('x1',' ','a','b')"},
            () -> rejects(() -> new Identification(" ", "a", "b", "", "")), true),
        new Case("M5", "(a): the paper is marked signed but has no signature or signer",
            new String[] {"UPDATE paper SET state='SIGNED'"}, null, true),
        new Case("M6", "(d): the paper's category is changed to a discovery request",
            new String[] {"UPDATE paper SET category='DISCOVERY_REQUEST'"},
            () -> rejects(() -> Paper.draft(Rule11.FRCP_11, new Header(h.id(), PaperCategory.DISCOVERY_REQUEST, h.title(), h.court(), h.matter(), h.proponent(), h.date(), h.provenanceNote()), body)), true),
        new Case("M7", "a link from a legal contention to a factual contention that does not exist",
            new String[] {"INSERT INTO supports_edge VALUES ('rule11b2_para_1','nope','PROPOSED')"},
            () -> rejects(() -> Paper.draft(Rule11.FRCP_11, h, new Body(body.legal(), body.facts(), body.denials(), body.denialsStatement(),
                List.of(new SupportsEdge("rule11b2_para_1", "nope", EdgeBasis.PROPOSED)), body.purpose(), body.verification()))), true),
        new Case("M8", "an evidence digest of the wrong length",
            new String[] {"UPDATE evidence SET sha256='abc' WHERE id='EV-E1-F1-2'"},
            () -> rejects(() -> new EvidenceItem("e", EvidenceKind.WEB_PAGE, "d", "s", "", null, "abc", false)), true),
        new Case("M9", "two factual contentions with the same sequence number",
            new String[] {"INSERT INTO factual_contention VALUES ('x1','P1',1,'testing','A duplicate number.')", "INSERT INTO fact_evidence VALUES ('x1','EV-E1-F3-17','')"},
            () -> rejects(() -> { var f = new ArrayList<>(body.facts()); FactualContention first = f.get(0); f.add(new FactualContention("x1", 1, "testing", "A duplicate number.", first.support()));
              Paper.draft(Rule11.FRCP_11, h, new Body(body.legal(), f, body.denials(), body.denialsStatement(), body.edges(), body.purpose(), body.verification())); }), true),
        new Case("M10", "a warrant of kind ARGUMENT without an argument",
            new String[] {"INSERT INTO warrant (legal_contention_id, kind, mode) VALUES ('rule11b2_para_1','ARGUMENT','EXTEND')"},
            () -> rejects(() -> new NonfrivolousArgument(ArgumentMode.EXTEND, null, List.of())), true));

    int disagreements = 0, unexpected = 0;
    System.out.printf("%-4s %-86s %-18s %-12s %s%n", "id", "seeded defect", "database", "java", "agree");
    for (Case cs : cases) {
      Path copy = tmp.resolve(cs.id() + ".sqlite");
      Files.copy(db, copy, StandardCopyOption.REPLACE_EXISTING);
      String dbVerdict;
      boolean dbRejected;
      boolean applied = true;
      try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + copy)) {
        try (Statement st = c.createStatement()) { st.execute("PRAGMA foreign_keys = ON"); }
        try (Statement st = c.createStatement()) { for (String q : cs.sql()) st.executeUpdate(q); }
        catch (SQLException e) { applied = false; }
        if (!applied) { dbVerdict = "constraint refused"; dbRejected = true; }
        else {
          List<String> v = Store.violations(c);
          dbRejected = !v.isEmpty();
          dbVerdict = dbRejected ? "view: " + v.get(0).substring(0, Math.min(12, v.get(0).length())) : "accepted";
        }
        boolean javaRejected;
        String jv;
        if (applied) {
          try { Store.load(c, "P1"); javaRejected = false; jv = "accepted"; } catch (Exception e) { javaRejected = true; jv = "rejected"; }
        } else {
          javaRejected = cs.javaRejectsDirectly() != null && cs.javaRejectsDirectly().getAsBoolean();
          jv = javaRejected ? "rejected (direct)" : "accepted";
        }
        boolean agree = javaRejected == dbRejected;
        boolean asExpected = dbRejected == cs.expectRejected() && javaRejected == cs.expectRejected();
        if (!agree) disagreements++;
        if (!asExpected) unexpected++;
        System.out.printf("%-4s %-86s %-18s %-12s %s%n", cs.id(), cs.what(), dbVerdict, jv, agree ? "yes" : "NO");
      }
    }
    System.out.println("disagreements between the database and the Java objects: " + disagreements + "; verdicts that differ from the expected one: " + unexpected);
    if (disagreements > 0 || unexpected > 0) System.exit(1);
  }

  static boolean rejects(Runnable r) {
    try { r.run(); return false; } catch (RuntimeException e) { return true; }
  }
}
