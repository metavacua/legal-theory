package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * The violation views report the rows that the row-by-row constraints cannot refuse: a list that must not be empty, an alternative that must be exactly one.
 * Each view has a scenario that breaks the rule it states and no other (the others stay silent), and there are rows that look like violations and are not; the
 * aggregate view {@code v_violation} is the union of them all.
 */
class SchemaViewsTest {

  @TempDir
  static Path shared;
  private static BaseStore base;

  @BeforeAll
  static void makeBase() {
    base = new BaseStore(shared);
  }

  private static TestStore fresh() {
    return base.copyIn(shared);
  }

  /** Statements that are all accepted, and leave one view, and no other, reporting. */
  private record Scenario(String view, String what, String... statements) {
    @Override
    public String toString() {
      return view + ": " + what;
    }
  }

  private static final String DIGEST = "'" + "b".repeat(64) + "'";

  private static final List<Scenario> VIOLATIONS = List.of(
      new Scenario("v_unwarranted_legal", "a legal contention loses its only warrant",
          "DELETE FROM warrant WHERE legal_contention_id = 'U1-L2'"),
      new Scenario("v_unwarranted_legal", "a legal contention is added with no warrant",
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('N1-L1', 'N1', 1, 'CLAIM', NULL, 'A claim with nothing to warrant it.')"),
      new Scenario("v_existing_law_without_authority", "an existing-law warrant loses its authorities",
          "DELETE FROM warrant_authority WHERE warrant_id = (SELECT id FROM warrant WHERE legal_contention_id = 'U1-L1' AND kind = 'EXISTING_LAW')"),
      new Scenario("v_unsupported_fact", "a factual contention is added with neither evidence nor identification",
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-F4', 'U1', 4, 'A bare assertion.')"),
      new Scenario("v_unsupported_fact", "an identified contention loses its identification",
          "DELETE FROM identification WHERE fact_id = 'U1-F3'"),
      new Scenario("v_evidenced_and_identified", "a contention that has evidence is identified as well, the trigger that refuses it being gone",
          "DROP TRIGGER identification_not_evidenced",
          "INSERT INTO identification (fact_id) VALUES ('U1-F1')"),
      new Scenario("v_evidenced_and_identified", "a contention that is identified gains evidence, the trigger that refuses it being gone",
          "DROP TRIGGER evidence_not_identified",
          "INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F3', 'EV-PF1', NULL)"),
      new Scenario("v_warranted_denial_without_evidence", "a denial warranted on the evidence loses its evidence",
          "DELETE FROM denial_evidence WHERE denial_id = 'U1-D1'"),
      new Scenario("v_belief_denial_without_identification", "a denial based on belief loses its identification",
          "DELETE FROM denial_identification WHERE denial_id = 'U1-D2'"),
      new Scenario("v_denial_with_both_bases", "a denial based on belief cites evidence as well",
          "INSERT INTO denial_evidence (denial_id, evidence_id, derivation) VALUES ('U1-D2', 'EV-PF1', NULL)"),
      new Scenario("v_denial_with_both_bases", "a denial warranted on the evidence has an identification as well",
          "INSERT INTO denial_identification (denial_id, what) VALUES ('U1-D1', 'a thing')"),
      new Scenario("v_denials_ambiguous", "a paper that lists denials states that it denies nothing",
          "UPDATE paper SET denials_statement = 'This paper denies no factual contention.' WHERE id = 'U1'"),
      new Scenario("v_signed_without_signature", "a signed paper loses its signature",
          "DELETE FROM signature WHERE paper_id = 'S1'"),
      new Scenario("v_signed_without_signature", "a signed paper loses its signers",
          "DELETE FROM signer WHERE paper_id = 'S1'"),
      new Scenario("v_signed_without_signature", "a paper is marked signed and has neither",
          "UPDATE paper SET state = 'SIGNED' WHERE id = 'N1'"),
      new Scenario("v_unsigned_with_signature", "an unsigned paper has a signature",
          "INSERT INTO signature (paper_id, signed_on, content_sha256) VALUES ('N1', '2000-01-03', " + DIGEST + ")"),
      new Scenario("v_unsigned_with_signature", "an unsigned paper has a signer",
          "INSERT INTO signer (paper_id, kind, name, address, email, telephone) VALUES ('N1', 'UNREPRESENTED_PARTY', 'a name', 'an address', 'a@example.invalid', '1')"),
      new Scenario("v_unsigned_with_signature", "a signed paper is marked unsigned",
          "UPDATE paper SET state = 'UNSIGNED' WHERE id = 'S1'"),
      new Scenario("v_verified_without_affidavit", "a verified paper loses its affidavit",
          "DELETE FROM affidavit WHERE paper_id = 'U1'"),
      new Scenario("v_verified_without_affidavit", "a paper is marked verified and has none",
          "UPDATE paper SET verification = 'VERIFIED' WHERE id = 'N1'"),
      new Scenario("v_affidavit_without_verification", "a paper that is not verified has an affidavit",
          "INSERT INTO affidavit (paper_id, declarant, text) VALUES ('N1', 'a declarant', 'a declaration')"),
      new Scenario("v_affidavit_without_verification", "a verified paper is marked not verified",
          "UPDATE paper SET verification = 'NOT_REQUIRED' WHERE id = 'U1'"),
      new Scenario("v_cross_paper_link", "a contention moves to another paper and its links now cross",
          "UPDATE legal_contention SET paper_id = 'S1', seq = 9 WHERE id = 'U1-L2'"),
      new Scenario("v_dangling_reference", "a contention moves to another paper and a reference of its paper names it still",
          "DELETE FROM supports_edge WHERE fact_id = 'U1-F3'",
          "UPDATE factual_contention SET paper_id = 'S1', seq = 9 WHERE id = 'U1-F3'"),
      new Scenario("v_dangling_reference", "a reference names a contention that its paper does not have, the trigger that refuses it being gone",
          "DROP TRIGGER contention_reference_same_paper",
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-F9')"),
      new Scenario("v_id_in_two_kinds", "a factual contention has the id of a legal contention of its paper, the trigger that refuses it being gone",
          "DROP TRIGGER factual_contention_id_unique",
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-L1', 'U1', 4, 'A fact with the id of a legal contention.')",
          "INSERT INTO identification (fact_id, what) VALUES ('U1-L1', 'a thing')"),
      new Scenario("v_id_in_two_kinds", "a denial has the id of a factual contention of its paper, the trigger that refuses it being gone",
          "DROP TRIGGER denial_id_unique",
          "INSERT INTO denial (id, paper_id, denies, basis) VALUES ('U1-F1', 'U1', 'A denial with the id of a fact.', 'BELIEF_OR_LACK_OF_INFORMATION')",
          "INSERT INTO denial_identification (denial_id, what) VALUES ('U1-F1', 'a thing')"));

  /** Changes that are accepted, and look like a violation until the rule is read exactly; every view stays silent. */
  private static final List<Scenario> NOT_VIOLATIONS = List.of(
      new Scenario("-", "a signed paper gets a further signer",
          "INSERT INTO signer (paper_id, kind, name, address, email, telephone) VALUES ('S1', 'UNREPRESENTED_PARTY', 'a name', 'an address', 'a@example.invalid', '1')"),
      new Scenario("-", "an evidenced contention exchanges its evidence for an identification: it is anticipated now",
          "DELETE FROM fact_evidence WHERE fact_id = 'U1-F1'", "INSERT INTO identification (fact_id) VALUES ('U1-F1')"),
      new Scenario("-", "an anticipated contention exchanges its identification for evidence: it is evidenced now",
          "DELETE FROM identification WHERE fact_id = 'U1-F3'", "INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F3', 'EV-PF1', NULL)"),
      new Scenario("-", "the identification of a contention is given a new source",
          "UPDATE identification SET source_ref = 'position 7', source_href = 'evidence/other.md' WHERE fact_id = 'U1-F2'"),
      new Scenario("-", "a contention with a warrant and a contention with evidence are added",
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('N1-L1', 'N1', 1, 'CLAIM', NULL, 'A claim.')",
          "INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES ('N1-L1', 'ARGUMENT', 'EXTEND', 'an argument')",
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('N1-F1', 'N1', 1, 'A fact.')",
          "INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('N1-F1', 'EV-PF1', NULL)"),
      new Scenario("-", "a paper becomes verified together with its affidavit",
          "UPDATE paper SET verification = 'VERIFIED' WHERE id = 'N1'",
          "INSERT INTO affidavit (paper_id, declarant, text) VALUES ('N1', 'a declarant', 'a declaration')"),
      new Scenario("-", "a paper states that it denies nothing once its denials are gone",
          "DELETE FROM denial_evidence WHERE denial_id = 'U1-D1'", "DELETE FROM denial_identification WHERE denial_id = 'U1-D2'",
          "DELETE FROM denial WHERE paper_id = 'U1'", "UPDATE paper SET denials_statement = 'This paper denies no factual contention.' WHERE id = 'U1'"),
      new Scenario("-", "a paper changes category within the scope of the rule",
          "UPDATE paper SET category = 'PLEADING' WHERE id = 'N1'"),
      new Scenario("-", "a contention of another paper has the id of a factual contention of this paper",
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('U1-F1', 'N1', 1, 'CLAIM', NULL, 'A claim.')",
          "INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES ('U1-F1', 'ARGUMENT', 'EXTEND', 'an argument')"),
      new Scenario("-", "a topic is written",
          "INSERT INTO fact_topic (fact_id, topic) VALUES ('U1-F3', 'a further topic')"),
      new Scenario("-", "a legal contention names a factual one, and a factual contention names a legal one",
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-L2', 'U1-F1')",
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-L2')"));

  private static List<String> reporting(TestStore store) throws SQLException {
    return store.violatingViews();
  }

  @Test
  void theBaseDatabaseHasNoViolationAndNoViewReports() throws SQLException {
    TestStore store = fresh();
    assertEquals(List.of(), reporting(store));
    assertEquals(0, store.count("SELECT count(*) FROM v_violation"));
  }

  @TestFactory
  Stream<DynamicTest> eachViolationIsReportedByTheViewThatStatesItAndByNoOther() {
    List<DynamicTest> tests = new ArrayList<>();
    for (Scenario scenario : VIOLATIONS) {
      tests.add(dynamicTest(scenario.toString(), () -> {
        TestStore store = fresh();
        store.execute(scenario.statements());
        assertEquals(List.of(scenario.view()), reporting(store), "the views that report after: " + String.join("; ", scenario.statements()));
        int rows = store.count("SELECT count(*) FROM " + scenario.view());
        assertTrue(rows >= 1);
        assertEquals(rows, store.count("SELECT count(*) FROM v_violation"), "v_violation has the rows of the view that reports, and no others");
        for (List<String> row : store.rows("SELECT provision, problem, object FROM v_violation")) {
          assertFalse(row.get(0).isBlank());
          assertFalse(row.get(1).isBlank());
          assertTrue(store.strings("SELECT object FROM " + scenario.view()).contains(row.get(2)), row.toString());
        }
      }));
    }
    return tests.stream();
  }

  @TestFactory
  Stream<DynamicTest> aChangeThatIsNotAViolationLeavesEveryViewSilent() {
    List<DynamicTest> tests = new ArrayList<>();
    for (Scenario scenario : NOT_VIOLATIONS) {
      tests.add(dynamicTest(scenario.toString(), () -> {
        TestStore store = fresh();
        store.execute(scenario.statements());
        assertEquals(List.of(), reporting(store));
        assertEquals(0, store.count("SELECT count(*) FROM v_violation"));
      }));
    }
    return tests.stream();
  }

  @Test
  void everyViolationViewHasAScenarioAndIsPartOfTheAggregateView() throws SQLException {
    Set<String> views = new LinkedHashSet<>(fresh().strings(
        "SELECT name FROM sqlite_master WHERE type = 'view' AND name LIKE 'v\\_%' ESCAPE '\\' AND name <> 'v_violation' ORDER BY name"));
    Set<String> covered = new LinkedHashSet<>();
    VIOLATIONS.forEach(s -> covered.add(s.view()));
    assertEquals(views, new LinkedHashSet<>(covered.stream().sorted().toList()), "every view of the schema has a scenario, and every scenario names a view of the schema");

    String aggregate = fresh().strings("SELECT sql FROM sqlite_master WHERE name = 'v_violation'").get(0);
    for (String view : views)
      assertTrue(java.util.regex.Pattern.compile("FROM\\s+" + view + "(?![A-Za-z0-9_])").matcher(aggregate).find(), "v_violation does not read " + view);
  }
}
