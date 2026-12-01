package io.github.metavacua.rule11.persistence.sqlite;

import java.net.URI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.persistence.row.AffidavitRow;
import io.github.metavacua.rule11.persistence.row.AuthorityRow;
import io.github.metavacua.rule11.persistence.row.CorruptStoreException;
import io.github.metavacua.rule11.persistence.row.DenialEvidenceRow;
import io.github.metavacua.rule11.persistence.row.DenialIdentificationRow;
import io.github.metavacua.rule11.persistence.row.DenialRow;
import io.github.metavacua.rule11.persistence.row.EvidenceRow;
import io.github.metavacua.rule11.persistence.row.FactEvidenceRow;
import io.github.metavacua.rule11.persistence.row.FactTopicRow;
import io.github.metavacua.rule11.persistence.row.FactualContentionRow;
import io.github.metavacua.rule11.persistence.row.IdentificationRow;
import io.github.metavacua.rule11.persistence.row.LegalContentionRow;
import io.github.metavacua.rule11.persistence.row.PaperRow;
import io.github.metavacua.rule11.persistence.row.PaperRows;
import io.github.metavacua.rule11.persistence.row.ReferenceRow;
import io.github.metavacua.rule11.persistence.row.RegimeExcludedCategoryRow;
import io.github.metavacua.rule11.persistence.row.RegimeRow;
import io.github.metavacua.rule11.persistence.row.SignatureRow;
import io.github.metavacua.rule11.persistence.row.SignerRow;
import io.github.metavacua.rule11.persistence.row.SupportsEdgeRow;
import io.github.metavacua.rule11.persistence.row.WarrantAuthorityRow;
import io.github.metavacua.rule11.persistence.row.WarrantRow;

/**
 * Reads rows from a connection, in the order of the paper: rows that have an order are read by their rowid (the order they were inserted in), so that a load
 * is deterministic. Every statement is fixed text, and the paper's id is bound to it. A row is read into its row record by one method for each record, at the
 * end of this class, which names the columns of the table; nothing is decided about the row here: {@code RowsToPaper} does that. {@code InsertRows} reads
 * the rows that the store holds already through the same methods.
 */
final class SelectRows {

  private static final String PAPER = "SELECT id, regime_id, category, title, court, matter, proponent, doc_date, purpose_text, "
      + "inquiry_text, denials_statement, verification, state FROM paper WHERE id = ?";
  private static final String SIGNERS = "SELECT id, paper_id, kind, name, address, email, telephone FROM signer WHERE paper_id = ? ORDER BY id";
  private static final String SIGNATURE = "SELECT paper_id, signed_on, content_sha256 FROM signature WHERE paper_id = ?";
  private static final String AFFIDAVIT = "SELECT paper_id, declarant, text FROM affidavit WHERE paper_id = ?";
  private static final String LEGAL = "SELECT id, paper_id, seq, kind, heading, text FROM legal_contention WHERE paper_id = ? ORDER BY rowid";
  private static final String WARRANTS = "SELECT w.id, w.legal_contention_id, w.kind, w.mode, w.argument FROM warrant w "
      + "JOIN legal_contention c ON c.id = w.legal_contention_id WHERE c.paper_id = ? ORDER BY w.id";
  private static final String WARRANT_AUTHORITIES = "SELECT a.warrant_id, a.authority_id FROM warrant_authority a "
      + "JOIN warrant w ON w.id = a.warrant_id JOIN legal_contention c ON c.id = w.legal_contention_id WHERE c.paper_id = ? ORDER BY a.rowid";
  private static final String AUTHORITIES = "SELECT id, kind, citation, url FROM authority WHERE id IN ("
      + "SELECT a.authority_id FROM warrant_authority a JOIN warrant w ON w.id = a.warrant_id JOIN legal_contention c ON c.id = w.legal_contention_id "
      + "WHERE c.paper_id = ?) ORDER BY id";
  private static final String FACTS = "SELECT id, paper_id, seq, text FROM factual_contention WHERE paper_id = ? ORDER BY rowid";
  private static final String FACT_TOPICS = "SELECT t.fact_id, t.topic FROM fact_topic t JOIN factual_contention f ON f.id = t.fact_id WHERE f.paper_id = ? ORDER BY t.rowid";
  private static final String FACT_EVIDENCE = "SELECT e.fact_id, e.evidence_id, e.derivation FROM fact_evidence e "
      + "JOIN factual_contention f ON f.id = e.fact_id WHERE f.paper_id = ? ORDER BY e.rowid";
  private static final String IDENTIFICATIONS = "SELECT i.fact_id, i.what, i.why_likely, i.plan, i.source_ref, i.source_href FROM identification i "
      + "JOIN factual_contention f ON f.id = i.fact_id WHERE f.paper_id = ? ORDER BY i.rowid";
  private static final String EVIDENCE = "SELECT id, kind, description, source, locator, retrieved, sha256, held_in_repository FROM evidence WHERE id IN ("
      + "SELECT e.evidence_id FROM fact_evidence e JOIN factual_contention f ON f.id = e.fact_id WHERE f.paper_id = ? "
      + "UNION SELECT e.evidence_id FROM denial_evidence e JOIN denial d ON d.id = e.denial_id WHERE d.paper_id = ?) ORDER BY id";
  // a link belongs to the paper if either of its ends does, so that a link across two papers is not left out of the paper it breaks
  private static final String EDGES = "SELECT legal_id, fact_id, basis FROM supports_edge "
      + "WHERE legal_id IN (SELECT id FROM legal_contention WHERE paper_id = ?) OR fact_id IN (SELECT id FROM factual_contention WHERE paper_id = ?) "
      + "ORDER BY rowid";
  private static final String REFERENCES = "SELECT paper_id, from_id, to_id FROM contention_reference WHERE paper_id = ? ORDER BY rowid";
  private static final String DENIALS = "SELECT id, paper_id, denies, basis FROM denial WHERE paper_id = ? ORDER BY rowid";
  private static final String DENIAL_EVIDENCE = "SELECT e.denial_id, e.evidence_id, e.derivation FROM denial_evidence e "
      + "JOIN denial d ON d.id = e.denial_id WHERE d.paper_id = ? ORDER BY e.rowid";
  private static final String DENIAL_IDENTIFICATIONS = "SELECT i.denial_id, i.what FROM denial_identification i "
      + "JOIN denial d ON d.id = i.denial_id WHERE d.paper_id = ? ORDER BY i.rowid";

  // what the store holds under an id: the regime and the rows that papers share, which a paper to be saved is compared with, and the paper itself
  private static final String STORED_PAPER = "SELECT id FROM paper WHERE id = ?";
  private static final String STORED_STATE = "SELECT state FROM paper WHERE id = ?";
  private static final String STORED_REGIME = "SELECT id, improper_purpose_scope, safe_harbor_days, source_status FROM regime WHERE id = ?";
  private static final String STORED_EXCLUDED = "SELECT regime_id, category FROM regime_excluded_category WHERE regime_id = ? ORDER BY category";
  private static final String STORED_AUTHORITY = "SELECT id, kind, citation, url FROM authority WHERE id = ?";
  private static final String STORED_EVIDENCE = "SELECT id, kind, description, source, locator, retrieved, sha256, held_in_repository FROM evidence WHERE id = ?";

  /** Reads the row that a result set is on into its record. */
  @FunctionalInterface
  private interface RecordReader<T> {
    T read(ResultSet result) throws SQLException;
  }

  private final Connection connection;

  SelectRows(Connection connection) {
    this.connection = connection;
  }

  // ------------------------------------------------------------------------------------------------ a paper

  /** The rows of the paper with this id, or nothing if the store has no such paper. */
  Optional<PaperRows> paper(PaperId id) throws SQLException {
    String paper = id.value();
    Optional<PaperRow> row = one(PaperRow.class, PAPER, SelectRows::paperRow, paper);
    if (row.isEmpty()) return Optional.empty();
    return Optional.of(new PaperRows(row.get(),
        list(SignerRow.class, SIGNERS, SelectRows::signerRow, paper),
        one(SignatureRow.class, SIGNATURE, SelectRows::signatureRow, paper),
        one(AffidavitRow.class, AFFIDAVIT, SelectRows::affidavitRow, paper),
        list(AuthorityRow.class, AUTHORITIES, SelectRows::authorityRow, paper),
        list(EvidenceRow.class, EVIDENCE, SelectRows::evidenceRow, paper, paper),
        list(LegalContentionRow.class, LEGAL, SelectRows::legalRow, paper),
        list(WarrantRow.class, WARRANTS, SelectRows::warrantRow, paper),
        list(WarrantAuthorityRow.class, WARRANT_AUTHORITIES, SelectRows::warrantAuthorityRow, paper),
        list(FactualContentionRow.class, FACTS, SelectRows::factRow, paper),
        list(FactTopicRow.class, FACT_TOPICS, SelectRows::factTopicRow, paper),
        list(FactEvidenceRow.class, FACT_EVIDENCE, SelectRows::factEvidenceRow, paper),
        list(IdentificationRow.class, IDENTIFICATIONS, SelectRows::identificationRow, paper),
        list(SupportsEdgeRow.class, EDGES, SelectRows::edgeRow, paper, paper),
        list(ReferenceRow.class, REFERENCES, SelectRows::referenceRow, paper),
        list(DenialRow.class, DENIALS, SelectRows::denialRow, paper),
        list(DenialEvidenceRow.class, DENIAL_EVIDENCE, SelectRows::denialEvidenceRow, paper),
        list(DenialIdentificationRow.class, DENIAL_IDENTIFICATIONS, SelectRows::denialIdentificationRow, paper)));
  }

  // ------------------------------------------------------------------------------------------------ what the store holds under an id

  boolean isPaperStored(String paperId) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(STORED_PAPER)) {
      statement.setString(1, paperId);
      try (ResultSet result = statement.executeQuery()) {
        return result.next();
      }
    }
  }

  /** The state that the store holds for a paper, or nothing if it holds no such paper. */
  Optional<String> storedState(String paperId) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(STORED_STATE)) {
      statement.setString(1, paperId);
      try (ResultSet result = statement.executeQuery()) {
        return result.next() ? Optional.ofNullable(result.getString("state")) : Optional.empty();
      }
    }
  }

  Optional<RegimeRow> storedRegime(String id) throws SQLException {
    return one(RegimeRow.class, STORED_REGIME, SelectRows::regimeRow, id);
  }

  List<RegimeExcludedCategoryRow> storedExcluded(String regimeId) throws SQLException {
    return list(RegimeExcludedCategoryRow.class, STORED_EXCLUDED, SelectRows::excludedRow, regimeId);
  }

  Optional<AuthorityRow> storedAuthority(String id) throws SQLException {
    return one(AuthorityRow.class, STORED_AUTHORITY, SelectRows::authorityRow, id);
  }

  Optional<EvidenceRow> storedEvidence(String id) throws SQLException {
    return one(EvidenceRow.class, STORED_EVIDENCE, SelectRows::evidenceRow, id);
  }

  // ------------------------------------------------------------------------------------------------ a query, and a row of it

  /** Every row that the statement gives, each read into a record. {@code parameters} are bound, in order, to the statement's question marks. */
  private <T> List<T> list(Class<T> type, String sql, RecordReader<T> reader, String... parameters) throws SQLException {
    List<T> records = new ArrayList<>();
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      for (int i = 0; i < parameters.length; i++) statement.setString(i + 1, parameters[i]);
      try (ResultSet result = statement.executeQuery()) {
        while (result.next()) records.add(read(type, reader, result));
      }
    }
    return records;
  }

  /** The one row that the statement gives, read into a record, or nothing if it gives none. Two rows where the schema allows one are a corrupt store. */
  private <T> Optional<T> one(Class<T> type, String sql, RecordReader<T> reader, String... parameters) throws SQLException {
    List<T> records = list(type, sql, reader, parameters);
    if (records.size() > 1) throw new CorruptStoreException("the store has " + records.size() + " rows that are read as " + type.getSimpleName() + " where it can have one");
    return records.stream().findFirst();
  }

  /**
   * Reads a row into its record. A row record does not hold null, so a null in a column that the schema declares NOT NULL (which a database that was made by
   * another schema can hold) fails here, and says which record and which column, instead of as a bare NullPointerException.
   */
  private static <T> T read(Class<T> type, RecordReader<T> reader, ResultSet result) throws SQLException {
    try {
      return reader.read(result);
    } catch (NullPointerException e) {
      throw new CorruptStoreException("a row that is read as a " + type.getSimpleName() + " has no value for '" + e.getMessage() + "', which the schema does not let it lack", e);
    }
  }

  private static PaperRow paperRow(ResultSet r) throws SQLException {
    return new PaperRow(r.getString("id"), r.getString("regime_id"), r.getString("category"), r.getString("title"), Optional.ofNullable(r.getString("court")), r.getString("matter"),
        r.getString("proponent"), r.getString("doc_date"), r.getString("purpose_text"), Optional.ofNullable(r.getString("inquiry_text")),
        Optional.ofNullable(r.getString("denials_statement")),
        r.getString("verification"), r.getString("state"));
  }

  private static SignerRow signerRow(ResultSet r) throws SQLException {
    return new SignerRow(r.getLong("id"), r.getString("paper_id"), r.getString("kind"), r.getString("name"), r.getString("address"), r.getString("email"),
        r.getString("telephone"));
  }

  private static SignatureRow signatureRow(ResultSet r) throws SQLException {
    return new SignatureRow(r.getString("paper_id"), r.getString("signed_on"), r.getString("content_sha256"));
  }

  private static AffidavitRow affidavitRow(ResultSet r) throws SQLException {
    return new AffidavitRow(r.getString("paper_id"), r.getString("declarant"), r.getString("text"));
  }

  private static AuthorityRow authorityRow(ResultSet r) throws SQLException {
    return new AuthorityRow(r.getString("id"), r.getString("kind"), r.getString("citation"), optionalLink(r, "authority", "url"));
  }

  private static EvidenceRow evidenceRow(ResultSet r) throws SQLException {
    return new EvidenceRow(r.getString("id"), r.getString("kind"), r.getString("description"), link(r, "evidence", "source"), Optional.ofNullable(r.getString("locator")),
        Optional.ofNullable(r.getString("retrieved")), Optional.ofNullable(r.getString("sha256")), r.getInt("held_in_repository"));
  }

  private static LegalContentionRow legalRow(ResultSet r) throws SQLException {
    return new LegalContentionRow(r.getString("id"), r.getString("paper_id"), r.getInt("seq"), r.getString("kind"), Optional.ofNullable(r.getString("heading")),
        r.getString("text"));
  }

  private static WarrantRow warrantRow(ResultSet r) throws SQLException {
    return new WarrantRow(r.getLong("id"), r.getString("legal_contention_id"), r.getString("kind"), Optional.ofNullable(r.getString("mode")),
        Optional.ofNullable(r.getString("argument")));
  }

  private static WarrantAuthorityRow warrantAuthorityRow(ResultSet r) throws SQLException {
    return new WarrantAuthorityRow(r.getLong("warrant_id"), r.getString("authority_id"));
  }

  private static FactualContentionRow factRow(ResultSet r) throws SQLException {
    return new FactualContentionRow(r.getString("id"), r.getString("paper_id"), r.getInt("seq"), r.getString("text"));
  }

  private static FactTopicRow factTopicRow(ResultSet r) throws SQLException {
    return new FactTopicRow(r.getString("fact_id"), r.getString("topic"));
  }

  private static FactEvidenceRow factEvidenceRow(ResultSet r) throws SQLException {
    return new FactEvidenceRow(r.getString("fact_id"), r.getString("evidence_id"), Optional.ofNullable(r.getString("derivation")));
  }

  private static IdentificationRow identificationRow(ResultSet r) throws SQLException {
    return new IdentificationRow(r.getString("fact_id"), Optional.ofNullable(r.getString("what")), Optional.ofNullable(r.getString("why_likely")),
        Optional.ofNullable(r.getString("plan")), Optional.ofNullable(r.getString("source_ref")), optionalLink(r, "identification", "source_href"));
  }

  /** A column that holds a link, as text, read as a URI. Text that is not one is a corrupt store, and the message names the link and the column it is in. */
  private static URI link(ResultSet r, String table, String column) throws SQLException {
    String text = Objects.requireNonNull(r.getString(column), table + "." + column);
    try {
      return URI.create(text);
    } catch (IllegalArgumentException e) {
      throw new CorruptStoreException(table + "." + column + " is '" + text + "', which is not a URI: " + e.getMessage(), e);
    }
  }

  private static Optional<URI> optionalLink(ResultSet r, String table, String column) throws SQLException {
    return r.getString(column) == null ? Optional.empty() : Optional.of(link(r, table, column));
  }

  private static SupportsEdgeRow edgeRow(ResultSet r) throws SQLException {
    return new SupportsEdgeRow(r.getString("legal_id"), r.getString("fact_id"), r.getString("basis"));
  }

  private static ReferenceRow referenceRow(ResultSet r) throws SQLException {
    return new ReferenceRow(r.getString("paper_id"), r.getString("from_id"), r.getString("to_id"));
  }

  private static DenialRow denialRow(ResultSet r) throws SQLException {
    return new DenialRow(r.getString("id"), r.getString("paper_id"), r.getString("denies"), r.getString("basis"));
  }

  private static DenialEvidenceRow denialEvidenceRow(ResultSet r) throws SQLException {
    return new DenialEvidenceRow(r.getString("denial_id"), r.getString("evidence_id"), Optional.ofNullable(r.getString("derivation")));
  }

  private static DenialIdentificationRow denialIdentificationRow(ResultSet r) throws SQLException {
    return new DenialIdentificationRow(r.getString("denial_id"), r.getString("what"));
  }

  private static RegimeRow regimeRow(ResultSet r) throws SQLException {
    int days = r.getInt("safe_harbor_days");
    return new RegimeRow(r.getString("id"), r.getString("improper_purpose_scope"), r.wasNull() ? OptionalInt.empty() : OptionalInt.of(days), r.getString("source_status"));
  }

  private static RegimeExcludedCategoryRow excludedRow(ResultSet r) throws SQLException {
    return new RegimeExcludedCategoryRow(r.getString("regime_id"), r.getString("category"));
  }
}
