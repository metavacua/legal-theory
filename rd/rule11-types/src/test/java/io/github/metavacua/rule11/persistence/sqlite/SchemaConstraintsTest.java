package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * Every constraint of the schema refuses a row that breaks it. The tests that cover NOT NULL, foreign keys and unique keys are generated from what the database
 * itself says about its tables (the {@code pragma} tables), so a constraint that is added to the schema is tested or the suite fails; the CHECK constraints and
 * the triggers are tested by hand, and the suite fails if any CHECK expression of the DDL was not made to fail. Each defect changes one thing in a row that is
 * accepted (see {@link Templates}), so the refusal can only be that constraint's.
 */
class SchemaConstraintsTest {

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

  /** What the database says when it refuses the statements; the test fails if it accepts them. */
  private static String refusal(TestStore store, String... statements) {
    SQLException e = assertThrows(SQLException.class, () -> store.execute(statements), "the database accepted: " + String.join("; ", statements));
    return e.getMessage();
  }

  private static List<String> tables() throws SQLException {
    return fresh().strings("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite\\_%' ESCAPE '\\' ORDER BY name");
  }

  // ------------------------------------------------------------------------------------------------ the templates are rows that are accepted

  @Test
  void everyTableOfTheSchemaHasATemplateAndEveryTemplateIsATable() throws SQLException {
    Set<String> templated = new LinkedHashSet<>();
    Templates.tables().forEach(templated::add);
    assertEquals(new LinkedHashSet<>(tables()), templated);
  }

  @TestFactory
  Stream<DynamicTest> aRowOfEveryTemplateIsAccepted() {
    List<DynamicTest> tests = new ArrayList<>();
    for (String table : Templates.tables())
      tests.add(dynamicTest(table, () -> assertDoesNotThrow(() -> fresh().execute(Templates.of(table).statements()))));
    return tests.stream();
  }

  // ------------------------------------------------------------------------------------------------ NOT NULL

  /** The names of the columns of a table that cannot be null, from the database's own description of it. */
  private static List<String> notNullColumns(String table) throws SQLException {
    List<String> names = new ArrayList<>();
    for (List<String> column : fresh().rows("SELECT name, \"notnull\" FROM pragma_table_info('" + table + "') ORDER BY cid"))
      if (column.get(1).equals("1")) names.add(column.get(0));
    return names;
  }

  @TestFactory
  Stream<DynamicTest> everyColumnThatCannotBeNullRefusesNull() throws SQLException {
    List<DynamicTest> tests = new ArrayList<>();
    for (String table : tables()) {
      Template template = Templates.of(table);
      for (String column : notNullColumns(table)) {
        tests.add(dynamicTest(table + "." + column, () -> {
          assertTrue(template.columns().containsKey(column), "the template of " + table + " has no value for the column " + column + ", which cannot be null");
          String message = refusal(fresh(), template.statements(Map.of(column, "NULL")));
          assertTrue(message.contains("NOT NULL constraint failed: " + table + "." + column), message);
        }));
      }
    }
    return tests.stream();
  }

  @Test
  void aCapabilityIsOptionalARegimeMayHaveNoSafeHarbor() throws SQLException {
    assertDoesNotThrow(() -> fresh().execute(Templates.of("regime").insert(Map.of("safe_harbor_days", "NULL"))));
    assertFalse(notNullColumns("regime").contains("safe_harbor_days"), "the days of a safe harbor may be absent");
  }

  @Test
  void everyPrimaryKeyThatIsNotTheRowidCannotBeNull() throws SQLException {
    // SQLite lets a TEXT PRIMARY KEY hold NULL unless NOT NULL is declared; an INTEGER PRIMARY KEY is the rowid and numbers itself
    List<String> unprotected = new ArrayList<>();
    for (String table : tables())
      for (List<String> column : fresh().rows("SELECT name, type, \"notnull\", pk FROM pragma_table_info('" + table + "')"))
        if (!column.get(3).equals("0") && !column.get(1).equals("INTEGER") && !column.get(2).equals("1")) unprotected.add(table + "." + column.get(0));
    assertEquals(List.of(), unprotected);
  }

  // ------------------------------------------------------------------------------------------------ FOREIGN KEY

  @TestFactory
  Stream<DynamicTest> everyForeignKeyRefusesAReferenceToARowThatIsNotThere() throws SQLException {
    List<DynamicTest> tests = new ArrayList<>();
    for (String table : tables()) {
      for (List<String> key : fresh().rows("SELECT \"from\", \"table\", \"to\" FROM pragma_foreign_key_list('" + table + "')")) {
        String column = key.get(0);
        tests.add(dynamicTest(table + "." + column + " -> " + key.get(1) + "." + key.get(2), () -> {
          String message = refusal(fresh(), Templates.of(table).statements(Map.of(column, "'no-such-row'")));
          assertTrue(message.contains("FOREIGN KEY constraint failed"), message);
        }));
      }
    }
    return tests.stream();
  }

  @Test
  void foreignKeysAreEnforcedOnAConnectionThatAsksForThem() throws SQLException {
    // the schema declares foreign keys, and SQLite ignores them on a connection that has not switched them on: the adapter always does, and this test says why
    TestStore store = fresh();
    try (java.sql.Connection connection = java.sql.DriverManager.getConnection(store.url()); java.sql.Statement statement = connection.createStatement()) {
      try (java.sql.ResultSet pragma = statement.executeQuery("PRAGMA foreign_keys")) {
        assertTrue(pragma.next());
        assertEquals(0, pragma.getInt(1), "SQLite's default");
      }
      statement.executeUpdate(Templates.of("regime_excluded_category").insert(Map.of("regime_id", "'no-such-row'")));
    }
    assertEquals(1, store.count("SELECT count(*) FROM regime_excluded_category WHERE regime_id = 'no-such-row'"));
  }

  // ------------------------------------------------------------------------------------------------ UNIQUE and PRIMARY KEY

  @TestFactory
  Stream<DynamicTest> everyUniqueKeyRefusesASecondRowWithTheSameKey() throws SQLException {
    List<DynamicTest> tests = new ArrayList<>();
    for (String table : tables()) {
      for (List<String> index : fresh().rows("SELECT name FROM pragma_index_list('" + table + "') WHERE \"unique\" = 1 ORDER BY name")) {
        List<String> key = new ArrayList<>();
        for (List<String> column : fresh().rows("SELECT name FROM pragma_index_info('" + index.get(0) + "') ORDER BY seqno")) key.add(column.get(0));
        tests.add(dynamicTest(table + " (" + String.join(", ", key) + ")", () -> {
          Template template = Templates.of(table);
          // the copy agrees in this key and differs in the other keys, so that only this key can refuse it
          Map<String, String> differs = new LinkedHashMap<>();
          for (Map.Entry<String, String> alternate : template.alternates().entrySet()) if (!key.contains(alternate.getKey())) differs.put(alternate.getKey(), alternate.getValue());
          TestStore store = fresh();
          store.execute(template.statements());
          String message = refusal(store, template.insert(differs));
          assertTrue(message.contains("UNIQUE constraint failed: "), message);
          for (String column : key) assertTrue(message.contains(table + "." + column), message);
        }));
      }
    }
    return tests.stream();
  }

  @Test
  void aNumberThatTheDatabaseGivesCannotBeGivenTwice() {
    for (String table : List.of("signer", "warrant")) {
      TestStore store = fresh();
      Template template = Templates.of(table);
      assertDoesNotThrow(() -> store.execute(template.statements()));
      String message = refusal(store, "INSERT INTO " + table + " (id, " + String.join(", ", template.columns().keySet()) + ") VALUES ((SELECT max(id) FROM " + table + "), "
          + String.join(", ", template.columns().values()) + ")");
      assertTrue(message.contains("UNIQUE constraint failed: " + table + ".id"), message);
    }
  }

  // ------------------------------------------------------------------------------------------------ CHECK

  /** A row of a table with some of the literals of its template replaced, and the CHECK constraint that must refuse it. */
  private record Defect(String table, Map<String, String> replaced) {
    static Defect of(String table, String column, String literal) {
      return new Defect(table, Map.of(column, literal));
    }

    static Defect of(String table, String column, String literal, String otherColumn, String otherLiteral) {
      return new Defect(table, Map.of(column, literal, otherColumn, otherLiteral));
    }
  }

  private static final String BLANK = "'   '";
  private static final String NOT_A_DATE = "'2000-02-30'";
  private static final String UPPER_CASE_DIGEST = "'" + "A".repeat(64) + "'";

  private static final List<Defect> CHECK_DEFECTS = List.of(
      Defect.of("regime", "id", BLANK), Defect.of("regime", "improper_purpose_scope", "'SOMETIMES'"),
      Defect.of("regime", "safe_harbor_days", "0"), Defect.of("regime", "safe_harbor_days", "'abc'"), Defect.of("regime", "safe_harbor_days", "1.5"),
      Defect.of("regime", "source_status", "'UNKNOWN'"),
      Defect.of("regime_excluded_category", "category", "'BRIEF'"),

      Defect.of("paper", "id", "'a b'"), Defect.of("paper", "id", "'-a'"), Defect.of("paper", "id", "''"),
      Defect.of("paper", "category", "'PLAIDING'"),
      Defect.of("paper", "title", BLANK), Defect.of("paper", "court", BLANK), Defect.of("paper", "matter", BLANK), Defect.of("paper", "proponent", BLANK),
      Defect.of("paper", "title", "''"), Defect.of("paper", "purpose_text", BLANK), Defect.of("paper", "inquiry_text", "'  '"), Defect.of("paper", "inquiry_text", "''"),
      Defect.of("paper", "doc_date", NOT_A_DATE), Defect.of("paper", "doc_date", "'2000-13-01'"), Defect.of("paper", "doc_date", "'2000-1-1'"),
      Defect.of("paper", "doc_date", "'2000-01-01 00:00'"), Defect.of("paper", "doc_date", "''"),
      Defect.of("paper", "denials_statement", "'  '"), Defect.of("paper", "verification", "'MAYBE'"), Defect.of("paper", "state", "'PENDING'"),

      Defect.of("signer", "kind", "'JUDGE'"), Defect.of("signer", "name", BLANK), Defect.of("signer", "address", BLANK),
      Defect.of("signer", "email", BLANK), Defect.of("signer", "telephone", BLANK),
      Defect.of("signature", "signed_on", NOT_A_DATE),
      Defect.of("signature", "content_sha256", "'abc'"), Defect.of("signature", "content_sha256", UPPER_CASE_DIGEST), Defect.of("signature", "content_sha256", "'" + "g".repeat(64) + "'"),
      Defect.of("affidavit", "declarant", BLANK), Defect.of("affidavit", "text", BLANK),

      Defect.of("paper", "id", "'identity'"), Defect.of("paper", "id", "'b_3_supported'"), Defect.of("paper", "id", "'a_signer_3'"),   // an id that the structure of a document gives a node of its own
      Defect.of("legal_contention", "id", "'identity'"), Defect.of("legal_contention", "id", "'b_2'"), Defect.of("legal_contention", "id", "'a_signer_12'"),
      Defect.of("legal_contention", "id", "'N1'"),                                     // the id of the paper
      Defect.of("factual_contention", "id", "'identity_1'"), Defect.of("factual_contention", "id", "'b_4_none'"), Defect.of("factual_contention", "id", "'a_signer_1'"),
      Defect.of("factual_contention", "id", "'N1'"),
      Defect.of("denial", "id", "'a_verification'"), Defect.of("denial", "id", "'b_lead_2'"), Defect.of("denial", "id", "'a_signer_7'"),
      Defect.of("denial", "id", "'N1'"),
      Defect.of("authority", "id", "'a b'"), Defect.of("authority", "kind", "'HEARSAY'"), Defect.of("authority", "citation", BLANK), Defect.of("authority", "url", "'  '"), Defect.of("authority", "url", "''"),
      Defect.of("evidence", "id", "'a b'"), Defect.of("evidence", "kind", "'RUMOUR'"), Defect.of("evidence", "description", BLANK), Defect.of("evidence", "source", BLANK),
      Defect.of("evidence", "retrieved", NOT_A_DATE), Defect.of("evidence", "retrieved", "''"),
      Defect.of("evidence", "sha256", "'abc'"), Defect.of("evidence", "sha256", UPPER_CASE_DIGEST), Defect.of("evidence", "sha256", "''"),
      Defect.of("evidence", "held_in_repository", "2"), Defect.of("evidence", "held_in_repository", "'yes'"),
      Defect.of("evidence", "locator", "'  '"), Defect.of("evidence", "locator", "''"),

      Defect.of("legal_contention", "id", "'a b'"),
      Defect.of("legal_contention", "seq", "0"), Defect.of("legal_contention", "seq", "-1"), Defect.of("legal_contention", "seq", "'abc'"), Defect.of("legal_contention", "seq", "1.5"),
      Defect.of("legal_contention", "kind", "'PLAINTIFF'"), Defect.of("legal_contention", "heading", "'  '"), Defect.of("legal_contention", "text", BLANK),
      Defect.of("warrant", "kind", "'OPINION'"), Defect.of("warrant", "mode", "'ABOLISH'"),
      Defect.of("warrant", "kind", "'EXISTING_LAW'"),                                  // existing law with a mode and an argument
      Defect.of("warrant", "mode", "NULL"), Defect.of("warrant", "argument", "NULL"), Defect.of("warrant", "argument", BLANK),
      Defect.of("warrant", "kind", "'EXISTING_LAW'", "mode", "NULL"),                  // existing law with an argument
      Defect.of("factual_contention", "id", "'a b'"),
      Defect.of("factual_contention", "seq", "0"), Defect.of("factual_contention", "seq", "'abc'"), Defect.of("factual_contention", "text", BLANK),
      Defect.of("fact_topic", "topic", BLANK), Defect.of("fact_topic", "topic", "''"),
      Defect.of("fact_evidence", "derivation", "'  '"),
      Defect.of("identification", "what", BLANK), Defect.of("identification", "why_likely", BLANK), Defect.of("identification", "plan", BLANK),
      Defect.of("identification", "source_ref", "'  '"), Defect.of("identification", "source_href", "'evidence/x.md'"),   // a link with no label
      Defect.of("identification", "source_href", "'  '", "source_ref", "'a source'"),   // a link that says nothing, for a source that has a label
      Defect.of("supports_edge", "basis", "'HUNCH'"),
      Defect.of("contention_reference", "to_id", "'U1-F1'"),                           // a contention that names itself

      Defect.of("denial", "id", "'a b'"), Defect.of("denial", "denies", BLANK), Defect.of("denial", "basis", "'GUESS'"),
      Defect.of("denial_evidence", "derivation", "'  '"),
      Defect.of("denial_identification", "what", BLANK));

  @Test
  void everyCheckConstraintRefusesARowThatBreaksItAndNoneIsLeftUntested() throws SQLException {
    Set<String> fired = new HashSet<>();
    List<String> wrongRefusals = new ArrayList<>();
    for (Defect defect : CHECK_DEFECTS) {
      String[] sql = Templates.of(defect.table()).statements(defect.replaced());
      SQLException e = assertThrows(SQLException.class, () -> fresh().execute(sql), "the database accepted: " + String.join("; ", sql));
      String expression = SchemaChecks.failedIn(e.getMessage());
      if (expression == null) wrongRefusals.add(String.join("; ", sql) + " was refused, but not by a CHECK constraint: " + e.getMessage());
      else fired.add(defect.table() + ": " + expression);
    }
    assertEquals(List.of(), wrongRefusals);

    Set<String> declared = new LinkedHashSet<>();
    for (String table : tables())
      for (String expression : SchemaChecks.declaredIn(fresh().strings("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = '" + table + "'").get(0)))
        declared.add(table + ": " + expression);
    Set<String> untested = new LinkedHashSet<>(declared);
    untested.removeAll(fired);
    assertEquals(Set.of(), untested, "CHECK constraints of the schema that no defect of this test made fail");
    Set<String> unknown = new LinkedHashSet<>(fired);
    unknown.removeAll(declared);
    assertEquals(Set.of(), unknown, "failures that name a CHECK constraint the DDL does not declare: the test reads the DDL or the message wrongly");
    assertTrue(declared.size() >= 62, "the schema has sixty-two CHECK constraints; this test found " + declared.size());
  }

  // ------------------------------------------------------------------------------------------------ triggers

  private static final Pattern RAISE = Pattern.compile("RAISE\\s*\\(\\s*ABORT\\s*,\\s*'([^']*)'");

  @Test
  void everyTriggerRefusesTheRowItGuardsAgainst() throws SQLException {
    Map<String, String> messages = new LinkedHashMap<>();   // the trigger, and the message it raises
    for (List<String> trigger : fresh().rows("SELECT name, sql FROM sqlite_master WHERE type = 'trigger' ORDER BY name")) {
      Matcher raise = RAISE.matcher(trigger.get(1));
      assertTrue(raise.find(), "trigger " + trigger.get(0) + " raises no message this test can read");
      messages.put(trigger.get(0), raise.group(1));
    }

    Map<String, List<String>> statementsFor = new LinkedHashMap<>();
    statementsFor.put("paper_scope", List.of());   // filled in below: one refusal for each excluded category
    statementsFor.put("paper_scope_update", List.of(
        "UPDATE paper SET category = 'DISCOVERY_MOTION' WHERE id = 'N1'"));
    statementsFor.put("supports_edge_same_paper", List.of(
        "INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES ('U1-L2', 'S1-F1', 'PROPOSED')"));
    statementsFor.put("supports_edge_same_paper_update", List.of(
        "UPDATE supports_edge SET fact_id = 'S1-F2' WHERE legal_id = 'U1-L1' AND fact_id = 'U1-F1'"));
    // a reference names contentions that its paper has, legal or factual, on insert and on update: one of another paper, and one that is nowhere
    statementsFor.put("contention_reference_same_paper", List.of(
        "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'S1-F1', 'U1-F3')",
        "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'S1-L1')",
        "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F9', 'U1-F3')",
        "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-L9')"));
    statementsFor.put("contention_reference_same_paper_update", List.of(
        "UPDATE contention_reference SET from_id = 'S1-F1' WHERE from_id = 'U1-F2'",
        "UPDATE contention_reference SET to_id = 'S1-F1' WHERE from_id = 'U1-F2'",
        "UPDATE contention_reference SET to_id = 'U1-F9' WHERE from_id = 'U1-F2'",
        "UPDATE contention_reference SET paper_id = 'S1' WHERE from_id = 'U1-F2'"));
    // a contention has evidentiary support or is specifically so identified, not both: each table refuses the rows of a contention that the other has, on insert and on update
    statementsFor.put("identification_not_evidenced", List.of("INSERT INTO identification (fact_id) VALUES ('U1-F1')"));
    statementsFor.put("identification_not_evidenced_update", List.of("UPDATE identification SET fact_id = 'U1-F1' WHERE fact_id = 'U1-F3'"));
    statementsFor.put("evidence_not_identified", List.of("INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F3', 'EV-PF1', NULL)"));
    statementsFor.put("evidence_not_identified_update", List.of("UPDATE fact_evidence SET fact_id = 'U1-F3' WHERE fact_id = 'U1-F1' AND evidence_id = 'EV-PF1'"));
    // an id names one thing in a paper: each kind refuses the id of each of the other two, on insert and on update
    statementsFor.put("legal_contention_id_unique", List.of(
        "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('U1-F1', 'U1', 9, 'CLAIM', NULL, 'x')",
        "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('U1-D1', 'U1', 9, 'CLAIM', NULL, 'x')"));
    statementsFor.put("legal_contention_id_unique_update", List.of(
        "UPDATE legal_contention SET id = 'U1-F1' WHERE id = 'U1-L2'",
        "UPDATE legal_contention SET id = 'U1-D1' WHERE id = 'U1-L2'"));
    statementsFor.put("factual_contention_id_unique", List.of(
        "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-L1', 'U1', 9, 'x')",
        "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-D1', 'U1', 9, 'x')"));
    statementsFor.put("factual_contention_id_unique_update", List.of(
        "UPDATE factual_contention SET id = 'U1-L1' WHERE id = 'U1-F3'",
        "UPDATE factual_contention SET id = 'U1-D1' WHERE id = 'U1-F3'"));
    statementsFor.put("denial_id_unique", List.of(
        "INSERT INTO denial (id, paper_id, denies, basis) VALUES ('U1-L1', 'U1', 'x', 'BELIEF_OR_LACK_OF_INFORMATION')",
        "INSERT INTO denial (id, paper_id, denies, basis) VALUES ('U1-F1', 'U1', 'x', 'BELIEF_OR_LACK_OF_INFORMATION')"));
    statementsFor.put("denial_id_unique_update", List.of(
        "UPDATE denial SET id = 'U1-L1' WHERE id = 'U1-D2'",
        "UPDATE denial SET id = 'U1-F1' WHERE id = 'U1-D2'"));

    Set<String> exercised = new LinkedHashSet<>();
    for (String category : List.of("DISCLOSURE", "DISCOVERY_REQUEST", "DISCOVERY_RESPONSE", "DISCOVERY_OBJECTION", "DISCOVERY_MOTION")) {
      String message = refusal(fresh(), Templates.of("paper").insert(Map.of("category", "'" + category + "'")));
      assertTrue(message.contains(messages.get("paper_scope")), category + ": " + message);
      exercised.add("paper_scope");
    }
    // the scope follows the regime as well as the category: a paper moved to a regime that excludes its category
    String moved = refusal(fresh(), Templates.of("regime").insert(),
        Templates.of("regime_excluded_category").insert(Map.of("regime_id", "'R2'", "category", "'OTHER_PAPER'")),
        "UPDATE paper SET regime_id = 'R2' WHERE id = 'N1'");
    assertTrue(moved.contains(messages.get("paper_scope_update")), moved);

    for (Map.Entry<String, List<String>> trigger : statementsFor.entrySet()) {
      for (String sql : trigger.getValue()) {
        String message = refusal(fresh(), sql);
        assertTrue(message.contains(messages.get(trigger.getKey())), trigger.getKey() + ": " + message);
        exercised.add(trigger.getKey());
      }
    }
    // moving a contention into a paper that has another kind of thing under its id is refused as well: it is accepted in the paper that it comes from
    String moved2 = refusal(fresh(), "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-L1', 'S1', 9, 'x')",
        "UPDATE factual_contention SET paper_id = 'U1', seq = 10 WHERE id = 'U1-L1'");
    assertTrue(moved2.contains(messages.get("factual_contention_id_unique_update")), moved2);
    assertEquals(messages.keySet(), exercised, "every trigger of the schema is exercised");
  }

  @Test
  void aRowThatTheTriggersLetThroughIsAcceptedSoThatTheyRefuseOnlyWhatTheyShould() {
    assertAll(
        () -> assertDoesNotThrow(() -> fresh().execute("UPDATE paper SET category = 'PLEADING' WHERE id = 'N1'")),
        () -> assertDoesNotThrow(() -> fresh().execute("UPDATE supports_edge SET fact_id = 'U1-F3' WHERE legal_id = 'U1-L1' AND fact_id = 'U1-F1'")),
        () -> assertDoesNotThrow(() -> fresh().execute("INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES ('U1-L2', 'U1-F1', 'PROPOSED')")),
        // a reference joins a legal and a factual contention, in either direction, and the same two as another reference does when it is the other way round
        () -> assertDoesNotThrow(() -> fresh().execute("INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-L2', 'U1-F1')")),
        () -> assertDoesNotThrow(() -> fresh().execute("INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-L1')")),
        () -> assertDoesNotThrow(() -> fresh().execute("INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-L2', 'U1-L1')")),
        () -> assertDoesNotThrow(() -> fresh().execute("INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-F2')")),
        () -> assertDoesNotThrow(() -> fresh().execute("UPDATE contention_reference SET to_id = 'U1-L1' WHERE from_id = 'U1-F2'")),
        () -> assertDoesNotThrow(() -> fresh().execute("INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-L1', 'S1', 9, 'x')")),
        () -> assertDoesNotThrow(() -> fresh().execute("DELETE FROM fact_evidence WHERE fact_id = 'U1-F1'", "INSERT INTO identification (fact_id) VALUES ('U1-F1')")),
        () -> assertDoesNotThrow(() -> fresh().execute("DELETE FROM identification WHERE fact_id = 'U1-F3'", "INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F3', 'EV-PF1', NULL)")));
  }
}
