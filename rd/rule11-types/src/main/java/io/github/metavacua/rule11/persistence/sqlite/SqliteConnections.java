package io.github.metavacua.rule11.persistence.sqlite;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

import javax.sql.DataSource;

/**
 * Opens the connections of the store, and makes SQLite enforce foreign keys on every one of them: SQLite does not unless each connection asks, and the schema
 * relies on them. The pragma is checked, because it is silently ignored inside a transaction and by a database that is not SQLite.
 *
 * <p>A URL for a private in-memory database ({@code :memory:}) is refused. Such a database exists only as long as the connection that made it, this store
 * opens a connection for each operation, and the second operation would find an empty database with no tables.
 */
final class SqliteConnections {

  private static final String PREFIX = "jdbc:sqlite:";

  /** Where a raw connection comes from: a data source, or the driver manager for a URL. */
  @FunctionalInterface
  interface Source {
    Connection open() throws SQLException;
  }

  private final Source source;

  private SqliteConnections(Source source) {
    this.source = source;
  }

  static SqliteConnections of(DataSource dataSource) {
    Objects.requireNonNull(dataSource, "dataSource");
    return new SqliteConnections(dataSource::getConnection);
  }

  static SqliteConnections of(String jdbcUrl) {
    Objects.requireNonNull(jdbcUrl, "jdbcUrl");
    if (!jdbcUrl.startsWith(PREFIX)) throw new IllegalArgumentException("not a SQLite JDBC URL (it does not start with " + PREFIX + "): " + jdbcUrl);
    String target = jdbcUrl.substring(PREFIX.length());
    if (target.isBlank() || target.contains(":memory:") || target.contains("mode=memory"))
      throw new IllegalArgumentException("an in-memory database lasts as long as the connection that opened it and this store opens one for each operation: "
          + "use a file, or hand over a DataSource that keeps a connection open: " + jdbcUrl);
    return new SqliteConnections(() -> DriverManager.getConnection(jdbcUrl));
  }

  /** A new connection that enforces foreign keys, or an {@link SQLException} that says it could not be made to. The caller closes the connection. */
  public Connection openConnection() throws SQLException {
    Connection connection = source.open();
    try {
      enforceForeignKeys(connection);
      return connection;
    } catch (SQLException | RuntimeException e) {
      try {
        connection.close();
      } catch (SQLException closing) {
        e.addSuppressed(closing);
      }
      throw e;
    }
  }

  private static void enforceForeignKeys(Connection connection) throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.execute("PRAGMA foreign_keys = ON");
      try (ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
        if (!result.next() || result.getInt(1) != 1)
          throw new SQLException("the connection does not enforce foreign keys, which the schema needs: PRAGMA foreign_keys = ON had no effect");
      }
    }
  }
}
