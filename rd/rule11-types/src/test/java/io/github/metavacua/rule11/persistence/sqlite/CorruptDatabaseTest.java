package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.persistence.row.CorruptStoreException;

/**
 * A database that someone has written to with the constraints off, or that an older schema made: what the database would have refused is in it, and the loader
 * refuses it in its turn, with a message that says which row. These are the defences behind the constraints, and nothing in the loader depends on them being
 * there.
 */
class CorruptDatabaseTest {

  @TempDir
  static Path shared;
  private static BaseStore base;

  @BeforeAll
  static void makeBase() {
    base = new BaseStore(shared);
  }

  private static void withoutConstraints(TestStore store, String... statements) throws SQLException {
    try (Connection connection = DriverManager.getConnection(store.url()); Statement statement = connection.createStatement()) {
      statement.execute("PRAGMA foreign_keys = OFF");
      statement.execute("PRAGMA ignore_check_constraints = ON");
      for (String sql : statements) statement.executeUpdate(sql);
    }
  }

  private static CorruptStoreException refusedLoading(TestStore store, String paper) {
    return assertThrows(CorruptStoreException.class, () -> store.repository().find(new PaperId(paper)));
  }

  @Test
  void aStateThatNamesNoAlternativeIsRefusedWithTheValue() throws SQLException {
    TestStore store = base.copyIn(shared);
    withoutConstraints(store, "UPDATE paper SET state = 'PENDING' WHERE id = 'N1'");
    assertTrue(refusedLoading(store, "N1").getMessage().contains("paper.state is 'PENDING'"));
    assertEquals(PersistenceFixtures.signed("S1"), store.repository().find(new PaperId("S1")).orElseThrow(), "the other papers load");
  }

  @Test
  void everyDiscriminatorThatNamesNoAlternativeIsRefusedWithTheValue() throws SQLException {
    String[][] cases = {
        {"UPDATE paper SET verification = 'MAYBE' WHERE id = 'U1'", "U1", "paper.verification is 'MAYBE'"},
        {"UPDATE signer SET kind = 'JUDGE' WHERE paper_id = 'S1'", "S1", "signer.kind is 'JUDGE'"},
        {"UPDATE warrant SET kind = 'OPINION' WHERE legal_contention_id = 'U1-L1' AND kind = 'EXISTING_LAW'", "U1", "warrant.kind is 'OPINION'"},
        {"UPDATE denial SET basis = 'GUESS' WHERE id = 'U1-D1'", "U1", "denial.basis is 'GUESS'"},
        {"UPDATE paper SET category = 'PLAIDING' WHERE id = 'N1'", "N1", "paper.category is 'PLAIDING'"},
        {"UPDATE legal_contention SET kind = 'PLAINTIFF' WHERE id = 'U1-L1'", "U1", "legal_contention.kind is 'PLAINTIFF'"},
        {"UPDATE warrant SET mode = 'ABOLISH' WHERE legal_contention_id = 'U1-L2'", "U1", "warrant.mode is 'ABOLISH'"},
        {"UPDATE authority SET kind = 'HEARSAY' WHERE id = 'AU-PF1'", "U1", "authority.kind is 'HEARSAY'"},
        {"UPDATE evidence SET kind = 'RUMOUR' WHERE id = 'EV-PF1'", "U1", "evidence.kind is 'RUMOUR'"},
        {"UPDATE supports_edge SET basis = 'HUNCH' WHERE legal_id = 'U1-L2'", "U1", "supports_edge.basis is 'HUNCH'"},
    };
    for (String[] c : cases) {
      TestStore store = base.copyIn(shared);
      withoutConstraints(store, c[0]);
      assertTrue(refusedLoading(store, c[1]).getMessage().contains(c[2]), c[0]);
    }
  }

  @Test
  void aReferenceToARowThatIsNotThereIsRefusedNotSkipped() throws SQLException {
    TestStore store = base.copyIn(shared);
    withoutConstraints(store, "INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F1', 'EV-NOPE', NULL)");
    assertTrue(refusedLoading(store, "U1").getMessage().contains("the evidence 'EV-NOPE', which the store does not have"));
  }

  @Test
  void aContentionThatHasEvidenceAndIsSpecificallySoIdentifiedIsRefusedWhereTheTriggersThatRefuseItAreGone() throws SQLException {
    TestStore evidenceFirst = base.copyIn(shared);
    withoutConstraints(evidenceFirst, "DROP TRIGGER identification_not_evidenced", "INSERT INTO identification (fact_id) VALUES ('U1-F1')");
    String message = refusedLoading(evidenceFirst, "U1").getMessage();
    assertTrue(message.startsWith("paper U1: factual contention U1-F1: "), message);
    assertTrue(message.contains("has evidentiary support or is identified, not both"), message);

    TestStore identifiedFirst = base.copyIn(shared);
    withoutConstraints(identifiedFirst, "DROP TRIGGER evidence_not_identified", "INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F3', 'EV-PF1', NULL)");
    message = refusedLoading(identifiedFirst, "U1").getMessage();
    assertTrue(message.startsWith("paper U1: factual contention U1-F3: ") && message.contains("has evidentiary support or is identified, not both"), message);
  }

  @Test
  void aReferenceThatNamesWhatThePaperDoesNotHaveOrNamesItselfIsRefusedWhereTheConstraintsThatRefuseItAreGone() throws SQLException {
    TestStore dangling = base.copyIn(shared);
    withoutConstraints(dangling, "DROP TRIGGER contention_reference_same_paper", "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-F9')");
    String message = refusedLoading(dangling, "U1").getMessage();
    assertTrue(message.startsWith("paper U1: reference U1-F1 -> U1-F9: "), message);
    assertTrue(message.contains("the contention 'U1-F9', which the paper does not have"), message);

    TestStore aDenial = base.copyIn(shared);
    withoutConstraints(aDenial, "DROP TRIGGER contention_reference_same_paper", "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-D1')");
    assertTrue(refusedLoading(aDenial, "U1").getMessage().contains("the contention 'U1-D1', which the paper does not have"), "the id of a denial is not that of a contention");

    TestStore itself = base.copyIn(shared);
    withoutConstraints(itself, "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-F1')");
    message = refusedLoading(itself, "U1").getMessage();
    assertTrue(message.startsWith("paper U1: reference U1-F1 -> U1-F1: ") && message.contains("a contention does not name itself"), message);
    assertEquals(PersistenceFixtures.signed("S1"), itself.repository().find(new PaperId("S1")).orElseThrow(), "the other papers load");
  }

  @Test
  void aRegimeThatTheCatalogueDoesNotKnowIsRefused() throws SQLException {
    TestStore store = base.copyIn(shared);
    withoutConstraints(store, "INSERT INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) VALUES ('FRCP 12', 'ANY', 21, 'PRIMARY_TEXT')",
        "UPDATE paper SET regime_id = 'FRCP 12' WHERE id = 'N1'");
    assertTrue(refusedLoading(store, "N1").getMessage().contains("the regime 'FRCP 12', which the catalogue does not know"));
  }

  @Test
  void anIdThatIsNotAnIdIsRefused() throws SQLException {
    TestStore store = base.copyIn(shared);
    withoutConstraints(store, "UPDATE legal_contention SET id = 'a b' WHERE id = 'U1-L2'", "UPDATE warrant SET legal_contention_id = 'a b' WHERE legal_contention_id = 'U1-L2'",
        "UPDATE supports_edge SET legal_id = 'a b' WHERE legal_id = 'U1-L2'");
    assertTrue(refusedLoading(store, "U1").getMessage().contains("a contention id is letters, digits"));
  }

  @Test
  void aNullWhereTheSchemaForbidsOneIsARowThatCannotBeRead() throws SQLException {
    // a database made by a schema without NOT NULL on the title: the row has a null, a row record cannot, and the message says which record and which column
    String schema = TestStore.schema().replace("title             TEXT NOT NULL CHECK (length(trim(title)) > 0),", "title             TEXT,");
    assertTrue(!schema.equals(TestStore.schema()), "the schema text has the line this test changes");
    TestStore store = TestStore.in(shared, schema);
    store.repository().save(PersistenceFixtures.smallest("NA"));
    store.execute("UPDATE paper SET title = NULL WHERE id = 'NA'");
    CorruptStoreException refused = refusedLoading(store, "NA");
    assertTrue(refused.getMessage().contains("PaperRow") && refused.getMessage().contains("'title'"), refused.getMessage());
  }

  @Test
  void twoRowsWhereTheSchemaAllowsOneAreRowsThatCannotBeRead() throws SQLException {
    // a database made by a schema whose affidavit has no primary key: the paper has two affidavits, and the loader does not choose between them
    String schema = TestStore.schema().replace("paper_id  TEXT NOT NULL PRIMARY KEY REFERENCES paper (id),\n  declarant", "paper_id  TEXT NOT NULL REFERENCES paper (id),\n  declarant");
    assertTrue(!schema.equals(TestStore.schema()), "the schema text has the line this test changes");
    TestStore store = TestStore.in(shared, schema);
    store.repository().save(PersistenceFixtures.unsigned("DU"));
    store.execute("INSERT INTO affidavit (paper_id, declarant, text) SELECT paper_id, declarant, text FROM affidavit");
    CorruptStoreException refused = refusedLoading(store, "DU");
    assertTrue(refused.getMessage().contains("2 rows") && refused.getMessage().contains("AffidavitRow"), refused.getMessage());
  }

  @Test
  void aTopicThatIsNullIsARowThatCannotBeRead() throws SQLException {
    // a database made by a schema whose topic may be null: a row record has no null to hold, and the message says which record and which column
    String schema = TestStore.schema().replace("topic   TEXT NOT NULL CHECK (length(trim(topic)) > 0),", "topic   TEXT,");
    assertTrue(!schema.equals(TestStore.schema()), "the schema text has the line this test changes");
    TestStore store = TestStore.in(shared, schema);
    store.repository().save(PersistenceFixtures.unsigned("NT"));
    store.execute("UPDATE fact_topic SET topic = NULL WHERE fact_id = 'NT-F1'");
    CorruptStoreException refused = refusedLoading(store, "NT");
    assertTrue(refused.getMessage().contains("FactTopicRow") && refused.getMessage().contains("'topic'"), refused.getMessage());
  }

  @Test
  void aTopicThatSaysNothingIsRefusedAtTheContentionThatHasIt() throws SQLException {
    TestStore store = base.copyIn(shared);
    withoutConstraints(store, "UPDATE fact_topic SET topic = '   ' WHERE fact_id = 'U1-F1'");
    String message = refusedLoading(store, "U1").getMessage();
    assertTrue(message.startsWith("paper U1: factual contention U1-F1: "), message);
    assertTrue(message.contains("a topic must not be blank"), message);
  }

  @Test
  void aStoreThatHoldsATextTheModelRefusesRefusesItAtTheRowThatHasIt() throws SQLException {
    TestStore store = base.copyIn(shared);
    withoutConstraints(store, "UPDATE identification SET what = '   ' WHERE fact_id = 'U1-F3'", "UPDATE denial_identification SET what = '' WHERE denial_id = 'U1-D2'");
    String message = refusedLoading(store, "U1").getMessage();
    assertTrue(message.startsWith("paper U1: "), message);
    assertTrue(message.contains("identification.what"), message);
  }
}
