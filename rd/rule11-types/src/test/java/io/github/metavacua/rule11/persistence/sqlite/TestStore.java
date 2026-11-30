package io.github.metavacua.rule11.persistence.sqlite;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;

/**
 * A SQLite file in a test's temporary directory, with the schema of {@code sql/schema.sql} installed. A file, not {@code :memory:}, because an in-memory
 * database is a different database for every connection. The tests reach it in two ways: through the repository, and by plain JDBC with foreign keys on, so that
 * they can put in the rows that a defect needs.
 */
final class TestStore {

  private final Path file;

  private TestStore(Path file) {
    this.file = file;
  }

  /** A new database in the directory, with the schema and no rows. */
  static TestStore in(Path directory) {
    return in(directory, schema());
  }

  /** A new database in the directory, with another schema: for a test that needs a database that the real schema would not let exist. */
  static TestStore in(Path directory, String schema) {
    Path file = directory.resolve("store-" + System.nanoTime() + ".sqlite");
    TestStore store = new TestStore(file);
    try (Connection connection = DriverManager.getConnection(store.url()); Statement statement = connection.createStatement()) {
      statement.executeUpdate(schema);
    } catch (SQLException e) {
      throw new IllegalStateException("the schema does not install: " + e.getMessage(), e);
    }
    return store;
  }

  /** A database that already exists, such as a copy of the base database. */
  static TestStore at(Path file) {
    return new TestStore(file);
  }

  /** The text of the schema, as the build puts it on the test classpath. */
  static String schema() {
    try (InputStream in = TestStore.class.getResourceAsStream("/schema.sql")) {
      if (in == null) throw new IllegalStateException("sql/schema.sql is not on the test classpath");
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  Path file() {
    return file;
  }

  String url() {
    return "jdbc:sqlite:" + file;
  }

  SqlitePaperRepository repository() {
    return new SqlitePaperRepository(url(), RegimeCatalogue.standard());
  }

  /** A plain JDBC connection with foreign keys on, as the adapter's own connections have them. The caller closes it. */
  Connection connection() throws SQLException {
    Connection connection = DriverManager.getConnection(url());
    try (Statement statement = connection.createStatement()) {
      statement.execute("PRAGMA foreign_keys = ON");
    }
    return connection;
  }

  /** Runs statements, each as it stands, and lets the first refusal through as the exception the database gave. */
  void execute(String... statements) throws SQLException {
    try (Connection connection = connection(); Statement statement = connection.createStatement()) {
      for (String sql : statements) statement.executeUpdate(sql);
    }
  }

  /** The first column of every row of a query, as text. */
  List<String> strings(String sql) throws SQLException {
    List<String> out = new ArrayList<>();
    try (Connection connection = connection(); Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
      while (rows.next()) out.add(rows.getString(1));
    }
    return out;
  }

  /** Every row of a query, each column as text ({@code NULL} for a null). */
  List<List<String>> rows(String sql) throws SQLException {
    List<List<String>> out = new ArrayList<>();
    try (Connection connection = connection(); Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
      int columns = rows.getMetaData().getColumnCount();
      while (rows.next()) {
        List<String> row = new ArrayList<>();
        for (int i = 1; i <= columns; i++) row.add(rows.getString(i) == null ? "NULL" : rows.getString(i));
        out.add(row);
      }
    }
    return out;
  }

  /** The number that a query that returns one number returns. */
  int count(String sql) throws SQLException {
    try (Connection connection = connection(); Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
      rows.next();
      return rows.getInt(1);
    }
  }

  /** The names of the views of the schema that report a violation, for the rows in the database now. */
  List<String> violatingViews() throws SQLException {
    List<String> out = new ArrayList<>();
    for (String view : strings("SELECT name FROM sqlite_master WHERE type = 'view' AND name LIKE 'v\\_%' ESCAPE '\\' AND name <> 'v_violation' ORDER BY name"))
      if (count("SELECT count(*) FROM " + view) > 0) out.add(view);
    return out;
  }
}
