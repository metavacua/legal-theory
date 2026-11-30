package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteDataSource;

import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.support.Fixtures;

/** The connections of the store: foreign keys on for every one of them, a DataSource or a URL, a URL that would lose the database refused, a store that fails says so. */
class SqliteConnectionsTest {

  @TempDir
  Path dir;

  private static int foreignKeys(Connection connection) throws SQLException {
    try (Statement statement = connection.createStatement(); ResultSet pragma = statement.executeQuery("PRAGMA foreign_keys")) {
      assertTrue(pragma.next());
      return pragma.getInt(1);
    }
  }

  @Test
  void everyConnectionTheStoreOpensEnforcesForeignKeys() throws SQLException {
    TestStore store = TestStore.in(dir);
    SqliteConnections connections = SqliteConnections.of(store.url());
    for (int i = 0; i < 3; i++) {
      try (Connection connection = connections.openConnection()) {
        assertEquals(1, foreignKeys(connection));
        try (Statement statement = connection.createStatement()) {
          SQLException refused = assertThrows(SQLException.class, () -> statement.executeUpdate(Templates.of("regime_excluded_category").insert(java.util.Map.of("regime_id", "'no-such-row'"))));
          assertTrue(refused.getMessage().contains("FOREIGN KEY constraint failed"), refused.getMessage());
        }
      }
    }
  }

  @Test
  void aDataSourceThatDoesNotEnforceForeignKeysIsMadeToDoSo() throws SQLException {
    TestStore store = TestStore.in(dir);
    SQLiteDataSource dataSource = new SQLiteDataSource();
    dataSource.setUrl(store.url());
    try (Connection plain = dataSource.getConnection()) {
      assertEquals(0, foreignKeys(plain), "what SQLite does when nobody asks");
    }
    try (Connection connection = SqliteConnections.of(dataSource).openConnection()) {
      assertEquals(1, foreignKeys(connection));
    }
    SqlitePaperRepository repository = new SqlitePaperRepository(dataSource, RegimeCatalogue.standard());
    UnsignedPaper<Frcp11> paper = Fixtures.everyKind();
    repository.save(paper);
    assertEquals(paper, repository.find(paper.id()).orElseThrow());
  }

  @Test
  void aConnectionThatCannotEnforceForeignKeysIsRefusedBecauseTheSchemaNeedsThem() {
    // the pragma does nothing inside a transaction, and a store that went on would hold dangling rows without a word
    SQLiteDataSource inTransaction = new SQLiteDataSource() {
      @Override
      public Connection getConnection() throws SQLException {
        Connection connection = super.getConnection();
        connection.setAutoCommit(false);
        return connection;
      }
    };
    inTransaction.setUrl(TestStore.in(dir).url());
    SQLException refused = assertThrows(SQLException.class, () -> SqliteConnections.of(inTransaction).openConnection());
    assertTrue(refused.getMessage().contains("does not enforce foreign keys"), refused.getMessage());
  }

  @Test
  void aPrivateInMemoryDatabaseIsRefusedBecauseEachConnectionWouldHaveItsOwnEmptyOne() {
    for (String url : new String[] {"jdbc:sqlite::memory:", "jdbc:sqlite:", "jdbc:sqlite:file::memory:?cache=shared", "jdbc:sqlite:file:store?mode=memory&cache=shared"}) {
      IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, () -> new SqlitePaperRepository(url, RegimeCatalogue.standard()), url);
      assertTrue(refused.getMessage().contains("in-memory"), refused.getMessage());
    }
  }

  @Test
  void aUrlThatIsNotASqliteUrlIsRefused() {
    assertThrows(IllegalArgumentException.class, () -> new SqlitePaperRepository("jdbc:h2:mem:x", RegimeCatalogue.standard()));
    assertThrows(NullPointerException.class, () -> new SqlitePaperRepository((String) null, RegimeCatalogue.standard()));
    assertThrows(NullPointerException.class, () -> new SqlitePaperRepository((javax.sql.DataSource) null, RegimeCatalogue.standard()));
    assertThrows(NullPointerException.class, () -> new SqlitePaperRepository("jdbc:sqlite:" + dir.resolve("x.sqlite"), null));
  }

  @Test
  void aDatabaseWithoutTheSchemaIsAStoreThatFailedAndSaysWhy() {
    SqlitePaperRepository repository = new SqlitePaperRepository("jdbc:sqlite:" + dir.resolve("empty.sqlite"), RegimeCatalogue.standard());
    PaperStoreException find = assertThrows(PaperStoreException.class, () -> repository.find(new PaperId("FX1")));
    assertTrue(find.getMessage().contains("no such table"), find.getMessage());
    PaperStoreException save = assertThrows(PaperStoreException.class, () -> repository.save(PersistenceFixtures.unsigned("EA")));
    assertTrue(save.getMessage().contains("no such table"), save.getMessage());
  }

  @Test
  void aFileThatIsNotADatabaseIsAStoreThatFailed() throws IOException {
    Path notADatabase = dir.resolve("text.sqlite");
    Files.writeString(notADatabase, "this is a text file, not a SQLite database, and it is long enough to have a header that is wrong ".repeat(40));
    SqlitePaperRepository repository = new SqlitePaperRepository("jdbc:sqlite:" + notADatabase, RegimeCatalogue.standard());
    assertThrows(PaperStoreException.class, () -> repository.find(new PaperId("FX1")));
  }
}
