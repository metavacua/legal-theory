package io.github.metavacua.rule11.architecture.bad.persistence.row;

import io.github.metavacua.rule11.architecture.bad.persistence.sqlite.BadSqliteTypes;

/** Deliberately bad classes of the {@code persistence.row} package, the rows and the mappers between rows and the model; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadRowTypes {

  private BadRowTypes() { }

  /** A fine row type, which no rule reports. */
  public record Fine(String text) { }

  /** The pure half of persistence must not use the JDBC API, though persistence may. */
  public record UsesTheDriver(javax.sql.DataSource source) { }

  /** The pure half of persistence must not import the adapter. */
  public record ImportsTheAdapter(BadSqliteTypes.Marker adapter) { }
}
