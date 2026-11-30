package io.github.metavacua.rule11.persistence.sqlite;

import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import javax.sql.DataSource;

import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.core.JdbiException;
import org.jdbi.v3.core.mapper.MappingException;

import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PaperRepository;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.persistence.row.CorruptStoreException;
import io.github.metavacua.rule11.persistence.row.PaperRows;
import io.github.metavacua.rule11.persistence.row.PaperToRows;
import io.github.metavacua.rule11.persistence.row.RegimeRows;
import io.github.metavacua.rule11.persistence.row.RowsToPaper;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;

/**
 * The relational adapter of {@link PaperRepository}: papers kept in a SQLite database whose schema is {@code sql/schema.sql}, read and written through JDBI.
 * Its package is the only one of the project that talks to a database; the rows and the mapping between rows and the model, in {@code persistence.row}, are pure.
 *
 * <p>A paper is saved whole, in the state it is in, in one transaction, and a paper that is already stored is never overwritten. A paper is loaded by calling
 * the constructors of the model, so a database that holds rows the model forbids does not yield a paper: it yields a {@link CorruptStoreException}.
 * Foreign keys are enforced on every connection. The store holds one row per authority id and per evidence id, shared by every paper, and one row per
 * contention and denial id: a second paper that gives the same id other content is refused with an {@link UnstorablePaperException}.
 *
 * <p>The database must already have the schema; this class does not create it. It opens a connection for each operation, so a URL of a private in-memory
 * database is refused.
 */
public final class SqlitePaperRepository implements PaperRepository {

  /** The primary result code of every constraint failure in SQLite ({@code SQLITE_CONSTRAINT}). */
  private static final int SQLITE_CONSTRAINT = 19;

  private final Jdbi jdbi;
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
    this.jdbi = Jdbi.create(connections);
    this.toRows = new PaperToRows(regimes);
    this.toPaper = new RowsToPaper(regimes);
  }

  @Override
  public Optional<Paper<? extends Regime>> find(PaperId id) {
    Objects.requireNonNull(id, "id");
    Optional<PaperRows> rows = reading(() -> jdbi.inTransaction(handle -> new SelectRows(handle).paper(id)));
    return rows.map(toPaper::paper);
  }

  @Override
  public Set<FactId> factsOnTopics(PaperId id, Set<String> topics) {
    Objects.requireNonNull(id, "id");
    Set<String> requested = Set.copyOf(topics);
    try {
      return reading(() -> jdbi.inTransaction(handle -> new SelectRows(handle).factsOnTopics(id, requested)));
    } catch (IllegalArgumentException e) {
      throw new CorruptStoreException("a factual contention of the paper " + id + " has an id that is not one: " + e.getMessage(), e);
    }
  }

  @Override
  public void save(Paper<? extends Regime> paper) {
    Objects.requireNonNull(paper, "paper");
    PaperRows rows = toRows.paper(paper);
    RegimeRows regime = toRows.regime(paper.regime());
    try {
      jdbi.useTransaction(handle -> new InsertRows(handle).paper(rows, regime));
    } catch (JdbiException e) {
      throw refused(paper.id(), e);
    }
  }

  /** Runs a read, and says what went wrong in terms of the store: a row that cannot be mapped is a corrupt store, anything else a store that failed. */
  private <T> T reading(Read<T> read) {
    try {
      return read.run();
    } catch (MappingException e) {
      throw new CorruptStoreException("a row of the store cannot be read: " + e.getMessage(), e);
    } catch (JdbiException e) {
      throw new PaperStoreException("the store could not be read: " + e.getMessage(), e);
    }
  }

  private static RuntimeException refused(PaperId id, JdbiException e) {
    if (e.getCause() instanceof SQLException sql && (sql.getErrorCode() & 0xFF) == SQLITE_CONSTRAINT)
      return new UnstorablePaperException("the store refuses the paper " + id + ": " + sql.getMessage(), e);
    return new PaperStoreException("the paper " + id + " could not be stored: " + e.getMessage(), e);
  }

  @FunctionalInterface
  private interface Read<T> {
    T run();
  }
}
