package io.github.metavacua.rule11.architecture.bad.persistence.sqlite;

/** The adapter's package, the one place that may use the JDBC API: nothing here is a violation of the rules about JDBC; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadSqliteTypes {

  private BadSqliteTypes() { }

  /** A fine adapter type, for the others to point at. */
  public record Marker() { }

  /** The adapter may use java.sql. */
  public record UsesSql(java.sql.Connection connection) { }
}
