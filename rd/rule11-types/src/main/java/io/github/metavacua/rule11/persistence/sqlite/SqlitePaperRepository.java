package io.github.metavacua.rule11.persistence.sqlite;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

import javax.sql.DataSource;

import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PaperRepository;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.persistence.row.CorruptStoreException;
import io.github.metavacua.rule11.persistence.row.PaperRows;
import io.github.metavacua.rule11.persistence.row.PaperToRows;
import io.github.metavacua.rule11.persistence.row.RegimeRows;
import io.github.metavacua.rule11.persistence.row.RowsToPaper;
import io.github.metavacua.rule11.persistence.row.SigningRows;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;

/**
 * The relational adapter of {@link PaperRepository}: papers kept in a SQLite database whose schema is {@code sql/schema.sql}, read and written with plain JDBC
 * ({@code java.sql}). Its package is the only one of the project that talks to a database; the rows and the mapping between rows and the model, in
 * {@code persistence.row}, are pure.
 *
 * <p>A paper is saved whole, in the state it is in, in one transaction, and a paper that is already stored is never overwritten. The one change that a stored paper
 * undergoes is the step from unsigned to signed, which {@link #recordSigning} records, again in one transaction. A paper is loaded by calling
 * the constructors of the model, so a database that holds rows the model forbids does not yield a paper: it yields a {@link CorruptStoreException}.
 * Foreign keys are enforced on every connection. The store holds one row per authority id and per evidence id, shared by every paper, and one row per
 * contention and denial id: a second paper that gives the same id other content is refused with an {@link UnstorablePaperException}.
 *
 * <p>The database must already have the schema; this class does not create it. It opens a connection for each operation, and closes it, so a URL of a private
 * in-memory database is refused.
 */
public final class SqlitePaperRepository implements PaperRepository {

  /** The primary result code of every constraint failure in SQLite ({@code SQLITE_CONSTRAINT}). */
  private static final int SQLITE_CONSTRAINT = 19;

  private final SqliteConnections connections;
  private final PaperToRows toRows;
  private final RowsToPaper toPaper;

  /** A repository over the database that a data source connects to. */
  public SqlitePaperRepository(DataSource dataSource, RegimeCatalogue regimes) {
    this(SqliteConnections.of(dataSource), regimes);
  }

  /** A repository over the SQLite database that a JDBC URL names ({@code jdbc:sqlite:path}); a URL of an in-memory database is refused. */
  public SqlitePaperRepository(String jdbcUrl, RegimeCatalogue regimes) {
    this(SqliteConnections.of(jdbcUrl), regimes);
  }

  private SqlitePaperRepository(SqliteConnections connections, RegimeCatalogue regimes) {
    Objects.requireNonNull(regimes, "regimes");
    this.connections = connections;
    this.toRows = new PaperToRows(regimes);
    this.toPaper = new RowsToPaper(regimes);
  }

  /** Reads the paper in one transaction, so that its rows are those of one moment. A row that cannot be read is a corrupt store, a failing database a store that failed. */
  @Override
  public Optional<Paper<? extends Regime>> find(PaperId id) {
    Objects.requireNonNull(id, "id");
    Optional<PaperRows> rows;
    try (Connection connection = connections.openConnection()) {
      connection.setAutoCommit(false);
      try {
        rows = new SelectRows(connection).paper(id);
        connection.commit();
      } catch (SQLException | RuntimeException e) {
        rollback(connection, e);
        throw e;
      }
    } catch (SQLException e) {
      throw new PaperStoreException("the store could not be read: " + e.getMessage(), e);
    }
    return rows.map(toPaper::paper);
  }

  /** Writes the paper in one transaction: all of it is stored, or none of it. */
  @Override
  public void save(Paper<? extends Regime> paper) {
    Objects.requireNonNull(paper, "paper");
    PaperRows rows = toRows.paper(paper);
    RegimeRows regime = toRows.regime(paper.regime());
    try (Connection connection = connections.openConnection()) {
      connection.setAutoCommit(false);
      try {
        new InsertRows(connection).paper(rows, regime);
        connection.commit();
      } catch (SQLException | RuntimeException e) {
        rollback(connection, e);
        throw e;
      }
    } catch (SQLException e) {
      throw refused("the paper " + paper.id(), e);
    }
  }

  /** Records the signing in one transaction: the state, the signers and the signature change, or nothing does. */
  @Override
  public void recordSigning(PaperId id, Signature signature) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(signature, "signature");
    SigningRows rows = toRows.signing(id, signature);
    try (Connection connection = connections.openConnection()) {
      connection.setAutoCommit(false);
      try {
        new InsertRows(connection).signing(rows);
        connection.commit();
      } catch (SQLException | RuntimeException e) {
        rollback(connection, e);
        throw e;
      }
    } catch (SQLException e) {
      throw refused("the signing of the paper " + id, e);
    }
  }

  /** Ends the transaction without keeping anything it did. If that fails too, the failure is attached to the one that made the rollback necessary. */
  private static void rollback(Connection connection, Exception failure) {
    try {
      connection.rollback();
    } catch (SQLException e) {
      failure.addSuppressed(e);
    }
  }

  private static RuntimeException refused(String what, SQLException e) {
    if ((e.getErrorCode() & 0xFF) == SQLITE_CONSTRAINT) return new UnstorablePaperException("the store refuses " + what + ": " + e.getMessage(), e);
    return new PaperStoreException(what + " could not be stored: " + e.getMessage(), e);
  }
}
