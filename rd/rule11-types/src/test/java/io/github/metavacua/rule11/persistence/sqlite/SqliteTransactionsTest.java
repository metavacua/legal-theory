package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.persistence.row.CorruptStoreException;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;

/**
 * What the adapter does with its connections, which the results of its operations cannot show, because SQLite ends a transaction and finalises its statements
 * on its own when a connection is closed: a transaction begins explicitly, before its first statement, and ends explicitly, by a commit when the work is done and
 * by a rollback when it is not, and every connection, statement and result set that an operation opens is closed, whatever the operation does.
 */
class SqliteTransactionsTest {

  @TempDir
  Path dir;

  private static SqlitePaperRepository over(RecordingDataSource source) {
    return new SqlitePaperRepository(source, RegimeCatalogue.standard());
  }

  private static int times(List<String> events, String event) {
    return Collections.frequency(events, event);
  }

  /** The events from the beginning of the one transaction that the events hold to the end, which is the closing of the connection. */
  private static List<String> theTransaction(List<String> events) {
    assertEquals(1, times(events, "setAutoCommit(false)"), events.toString());
    return events.subList(events.indexOf("setAutoCommit(false)"), events.size());
  }

  private static void assertEndsWithTheClosingOfTheConnection(List<String> events) {
    assertTrue(events.get(events.size() - 1).startsWith("close Connection#"), events.toString());
  }

  // ------------------------------------------------------------------------------------------------ a save

  @Test
  void aSaveBeginsOneTransactionBeforeItsFirstStatementAndCommitsAfterItsLastAndThenClosesTheConnection() {
    TestStore store = TestStore.in(dir);
    RecordingDataSource source = new RecordingDataSource(store.url(), false);
    over(source).save(PersistenceFixtures.unsigned("TA"));

    List<String> events = source.events();
    List<String> transaction = theTransaction(events);
    assertEquals(1, times(events, "commit"), events.toString());
    assertEquals(0, times(events, "rollback"), events.toString());
    assertTrue(transaction.get(1).startsWith("prepare INSERT"), "the first statement of the transaction is a write, which takes the write lock: " + transaction.get(1));
    int commit = transaction.indexOf("commit");
    assertTrue(transaction.subList(1, commit).stream().anyMatch(e -> e.equals("executeUpdate")), "there is work in the transaction");
    assertEquals(List.of("commit", transaction.get(transaction.size() - 1)), transaction.subList(commit, transaction.size()), "after the commit, nothing but the closing of the connection");
    assertEndsWithTheClosingOfTheConnection(events);
    assertEquals(Set.of(), source.stillOpen());
  }

  @Test
  void aSaveThatTheStoreRefusesRollsBackNeverCommitsAndClosesEverything() throws SQLException {
    TestStore store = TestStore.in(dir);
    store.execute("CREATE TRIGGER refuse_edges BEFORE INSERT ON supports_edge BEGIN SELECT RAISE(ABORT, 'refused for the test'); END");
    RecordingDataSource source = new RecordingDataSource(store.url(), false);

    assertThrows(UnstorablePaperException.class, () -> over(source).save(PersistenceFixtures.unsigned("TB")));

    List<String> events = source.events();
    List<String> transaction = theTransaction(events);
    assertEquals(1, times(events, "rollback"), events.toString());
    assertEquals(0, times(events, "commit"), events.toString());
    assertEquals(List.of("rollback", transaction.get(transaction.size() - 1)), transaction.subList(transaction.size() - 2, transaction.size()), "the rollback is the last thing done");
    assertEndsWithTheClosingOfTheConnection(events);
    assertEquals(Set.of(), source.stillOpen());
    assertEquals(Optional.empty(), store.repository().find(new PaperId("TB")));
  }

  @Test
  void aPaperThatIsAlreadyStoredIsRolledBackNotCommittedAndTheConnectionIsClosed() {
    TestStore store = TestStore.in(dir);
    RecordingDataSource source = new RecordingDataSource(store.url(), false);
    over(source).save(PersistenceFixtures.unsigned("TC"));
    RecordingDataSource second = new RecordingDataSource(store.url(), false);

    assertThrows(DuplicatePaperException.class, () -> over(second).save(PersistenceFixtures.unsigned("TC")));

    // the refusal comes from inside the transaction, as an exception that is not an SQLException: it is rolled back all the same, and the connection is closed
    List<String> events = second.events();
    theTransaction(events);
    assertEquals(1, times(events, "rollback"), events.toString());
    assertEquals(0, times(events, "commit"), events.toString());
    assertEquals(Set.of(), second.stillOpen());
  }

  @Test
  void aSaveToADatabaseWithoutTheSchemaRollsBackAndClosesEverything() {
    RecordingDataSource source = new RecordingDataSource("jdbc:sqlite:" + dir.resolve("empty.sqlite"), false);

    assertThrows(PaperStoreException.class, () -> over(source).save(PersistenceFixtures.unsigned("TD")));

    List<String> events = source.events();
    theTransaction(events);
    assertEquals(1, times(events, "rollback"), events.toString());
    assertEquals(0, times(events, "commit"), events.toString());
    assertEquals(Set.of(), source.stillOpen());
  }

  // ------------------------------------------------------------------------------------------------ a signing

  private static final Signature SIGNATURE = PersistenceFixtures.signed("TX").signature();

  @Test
  void aSigningBeginsOneTransactionWithAWriteCommitsOnceAndClosesEverything() {
    TestStore store = TestStore.in(dir);
    store.repository().save(PersistenceFixtures.smallest("TS"));
    RecordingDataSource source = new RecordingDataSource(store.url(), false);

    over(source).recordSigning(new PaperId("TS"), SIGNATURE);

    List<String> events = source.events();
    List<String> transaction = theTransaction(events);
    assertEquals(1, times(events, "commit"), events.toString());
    assertEquals(0, times(events, "rollback"), events.toString());
    assertTrue(transaction.get(1).startsWith("prepare UPDATE paper SET state"), "the first statement of the transaction is the write of the state, which takes the write lock: " + transaction.get(1));
    assertEquals(List.of("commit", transaction.get(transaction.size() - 1)), transaction.subList(transaction.indexOf("commit"), transaction.size()));
    assertEndsWithTheClosingOfTheConnection(events);
    assertEquals(Set.of(), source.stillOpen());
  }

  @Test
  void aSigningThatIsRefusedBecauseThePaperIsNotThereOrIsSignedRollsBackNeverCommitsAndClosesEverything() {
    TestStore store = TestStore.in(dir);
    store.repository().save(PersistenceFixtures.signed("TT"));
    for (String id : List.of("TT", "NOT-THERE")) {
      RecordingDataSource source = new RecordingDataSource(store.url(), false);
      assertThrows(RuntimeException.class, () -> over(source).recordSigning(new PaperId(id), SIGNATURE));
      List<String> events = source.events();
      theTransaction(events);
      assertEquals(1, times(events, "rollback"), id + ": " + events);
      assertEquals(0, times(events, "commit"), id + ": " + events);
      assertEquals(Set.of(), source.stillOpen());
    }
  }

  @Test
  void aSigningInADatabaseWithoutTheSchemaRollsBackAndClosesEverything() {
    RecordingDataSource source = new RecordingDataSource("jdbc:sqlite:" + dir.resolve("empty.sqlite"), false);

    assertThrows(PaperStoreException.class, () -> over(source).recordSigning(new PaperId("TU"), SIGNATURE));

    List<String> events = source.events();
    theTransaction(events);
    assertEquals(1, times(events, "rollback"), events.toString());
    assertEquals(0, times(events, "commit"), events.toString());
    assertEquals(Set.of(), source.stillOpen());
  }

  // ------------------------------------------------------------------------------------------------ a find

  @Test
  void aFindReadsInOneTransactionThatItCommitsAndThenClosesTheConnection() {
    TestStore store = TestStore.in(dir);
    store.repository().save(PersistenceFixtures.signed("TE"));
    RecordingDataSource source = new RecordingDataSource(store.url(), false);

    assertTrue(over(source).find(new PaperId("TE")).isPresent());

    List<String> events = source.events();
    List<String> transaction = theTransaction(events);
    assertEquals(1, times(events, "commit"), events.toString());
    assertEquals(0, times(events, "rollback"), events.toString());
    assertTrue(transaction.stream().filter(e -> e.startsWith("prepare ")).count() > 10, "the paper is read in many statements, which one transaction keeps to one moment");
    assertTrue(transaction.stream().filter(e -> e.startsWith("prepare ")).allMatch(e -> e.startsWith("prepare SELECT")), "and it writes nothing");
    assertEquals(List.of("commit", transaction.get(transaction.size() - 1)), transaction.subList(transaction.indexOf("commit"), transaction.size()));
    assertEndsWithTheClosingOfTheConnection(events);
    assertEquals(Set.of(), source.stillOpen());
  }

  @Test
  void aFindOfAPaperThatIsNotStoredEndsItsTransactionAndClosesEverythingToo() {
    TestStore store = TestStore.in(dir);
    RecordingDataSource source = new RecordingDataSource(store.url(), false);

    assertEquals(Optional.empty(), over(source).find(new PaperId("TF")));

    List<String> events = source.events();
    theTransaction(events);
    assertEquals(1, times(events, "commit"), events.toString());
    assertEquals(Set.of(), source.stillOpen());
  }

  @Test
  void aFindThatCannotReadARowRollsBackAndClosesEverything() throws SQLException {
    String schema = TestStore.schema().replace("title             TEXT NOT NULL CHECK (length(trim(title)) > 0),", "title             TEXT,");
    assertTrue(!schema.equals(TestStore.schema()), "the schema text has the line this test changes");
    TestStore store = TestStore.in(dir, schema);
    store.repository().save(PersistenceFixtures.smallest("TG"));
    store.execute("UPDATE paper SET title = NULL WHERE id = 'TG'");
    RecordingDataSource source = new RecordingDataSource(store.url(), false);

    assertThrows(CorruptStoreException.class, () -> over(source).find(new PaperId("TG")));

    List<String> events = source.events();
    theTransaction(events);
    assertEquals(1, times(events, "rollback"), events.toString());
    assertEquals(0, times(events, "commit"), events.toString());
    assertEquals(Set.of(), source.stillOpen());
  }

  @Test
  void aFindInADatabaseWithoutTheSchemaRollsBackAndClosesEverything() {
    RecordingDataSource source = new RecordingDataSource("jdbc:sqlite:" + dir.resolve("empty.sqlite"), false);

    assertThrows(PaperStoreException.class, () -> over(source).find(new PaperId("TH")));

    List<String> events = source.events();
    theTransaction(events);
    assertEquals(1, times(events, "rollback"), events.toString());
    assertEquals(0, times(events, "commit"), events.toString());
    assertEquals(Set.of(), source.stillOpen());
  }

  // ------------------------------------------------------------------------------------------------ a connection that is refused

  @Test
  void aConnectionThatIsRefusedBecauseItCannotEnforceForeignKeysIsClosed() {
    RecordingDataSource source = new RecordingDataSource(TestStore.in(dir).url(), true);

    SQLException refused = assertThrows(SQLException.class, () -> SqliteConnections.of(source).openConnection());

    assertTrue(refused.getMessage().contains("does not enforce foreign keys"), refused.getMessage());
    assertEquals(Set.of(), source.stillOpen());
    assertEquals(1, times(source.events(), "close Connection#1"), source.events().toString());
  }
}
