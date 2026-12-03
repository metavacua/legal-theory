package io.github.metavacua.rule11.persistence.sqlite;

import java.net.URI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
import io.github.metavacua.rule11.persistence.row.RegimeRows;
import io.github.metavacua.rule11.persistence.row.SignatureRow;
import io.github.metavacua.rule11.persistence.row.SigningRows;
import io.github.metavacua.rule11.persistence.row.SignerRow;
import io.github.metavacua.rule11.persistence.row.SupportsEdgeRow;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;
import io.github.metavacua.rule11.persistence.row.WarrantAuthorityRow;
import io.github.metavacua.rule11.persistence.row.WarrantRow;

/**
 * Writes the rows of one paper through a connection that is inside a transaction, in the order the foreign keys need. It never overwrites: a paper that is
 * already stored is refused, and so is an authority, an item of evidence or a regime that is stored with other content than the paper gives it (they are shared
 * between papers, one row per id). Rows that the database numbers itself (signers and warrants) are written without a number, and a warrant's
 * authorities are written under the number the database gave it. Every statement is fixed text, and the values are bound to it.
 */
final class InsertRows {

  private final Connection connection;
  private final SelectRows stored;

  InsertRows(Connection connection) {
    this.connection = connection;
    this.stored = new SelectRows(connection);
  }

  void paper(PaperRows rows, RegimeRows regime) throws SQLException {
    regime(regime);   // the first statement is a write, so the transaction takes the write lock before it reads anything
    PaperRow paper = rows.paper();
    if (stored.isPaperStored(paper.id())) throw new DuplicatePaperException("a paper with the id " + paper.id() + " is already stored: saving does not overwrite");

    authorities(rows.authorities());
    evidence(rows.evidence());

    paperRow(paper);
    signers(rows.signers());
    if (rows.signature().isPresent()) signatureRow(rows.signature().get());
    if (rows.affidavit().isPresent()) affidavitRow(rows.affidavit().get());

    legal(rows.legal());
    warrants(rows.warrants(), rows.warrantAuthorities());

    facts(rows.facts());
    factTopics(rows.factTopics());
    factEvidence(rows.factEvidence());
    identifications(rows.identifications());
    edges(rows.edges());
    references(rows.references());   // after the contentions that the rows name: the schema refuses a reference to a contention that the paper does not have

    denials(rows.denials());
    denialEvidence(rows.denialEvidence());
    denialIdentifications(rows.denialIdentifications());
  }

  /**
   * Records the signing of a paper that is stored unsigned: its state becomes SIGNED, and its signers and its signature are written, and nothing else is touched. The
   * first statement is the write of the state, which takes the write lock before anything is read, and which only a paper that is UNSIGNED takes: a paper that is
   * not stored, or is signed already, is found out by the statement that changed no row.
   */
  void signing(SigningRows rows) throws SQLException {
    int changed;
    try (PreparedStatement statement = connection.prepareStatement("UPDATE paper SET state = 'SIGNED' WHERE id = ? AND state = 'UNSIGNED'")) {
      statement.setString(1, rows.paperId());
      changed = statement.executeUpdate();
    }
    if (changed == 0) {
      String state = stored.storedState(rows.paperId()).orElseThrow(() -> new PaperNotStoredException("no paper with the id " + rows.paperId() + " is stored, so there is none to sign"));
      if (state.equals("SIGNED")) throw new AlreadySignedException("the paper " + rows.paperId() + " is signed already: a signing is recorded once");
      throw new CorruptStoreException("paper.state of the paper " + rows.paperId() + " is '" + state + "', which is neither UNSIGNED nor SIGNED");
    }
    signers(rows.signers());
    signatureRow(rows.signature());
  }

  /** Writes the regime if the store has none with this id, and otherwise requires the stored regime to be the one the paper names. */
  private void regime(RegimeRows regime) throws SQLException {
    RegimeRow row = regime.regime();
    int written;
    try (PreparedStatement statement = connection.prepareStatement(
        "INSERT OR IGNORE INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) VALUES (?, ?, ?, ?)")) {
      statement.setString(1, row.id());
      statement.setString(2, row.improperPurposeScope());
      if (row.safeHarborDays().isPresent()) statement.setInt(3, row.safeHarborDays().getAsInt());
      else statement.setNull(3, Types.INTEGER);
      statement.setString(4, row.sourceStatus());
      written = statement.executeUpdate();
    }
    if (written == 1) {
      excluded(regime.excluded());
      return;
    }
    RegimeRow storedRegime = stored.storedRegime(row.id()).orElseThrow(() -> new UnstorablePaperException("the store did not take the regime " + row));
    List<RegimeExcludedCategoryRow> storedExcluded = stored.storedExcluded(row.id());
    if (!storedRegime.equals(row) || !storedExcluded.equals(regime.excluded()))
      throw new UnstorablePaperException("the store holds the regime " + row.id() + " as " + storedRegime + " excluding " + storedExcluded
          + ", and the regime the paper names is " + row + " excluding " + regime.excluded());
  }

  private void excluded(List<RegimeExcludedCategoryRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO regime_excluded_category (regime_id, category) VALUES (?, ?)")) {
      for (RegimeExcludedCategoryRow row : rows) {
        statement.setString(1, row.regimeId());
        statement.setString(2, row.category());
        statement.executeUpdate();
      }
    }
  }

  /** Writes each authority that the store does not have, and requires each that it has to be the one the paper gives. */
  private void authorities(List<AuthorityRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO authority (id, kind, citation, url) VALUES (?, ?, ?, ?)")) {
      for (AuthorityRow row : rows) {
        Optional<AuthorityRow> held = stored.storedAuthority(row.id());
        if (held.isEmpty()) {
          statement.setString(1, row.id());
          statement.setString(2, row.kind());
          statement.setString(3, row.citation());
          statement.setString(4, row.url().map(URI::toString).orElse(null));
          statement.executeUpdate();
        } else if (!held.get().equals(row))
          throw new UnstorablePaperException("the store holds the authority " + row.id() + " as " + held.get() + ", and the paper has " + row + ": one id names one authority");
      }
    }
  }

  /** Writes each item of evidence that the store does not have, and requires each that it has to be the one the paper gives. */
  private void evidence(List<EvidenceRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(
        "INSERT INTO evidence (id, kind, description, source, locator, retrieved, sha256, held_in_repository) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
      for (EvidenceRow row : rows) {
        Optional<EvidenceRow> held = stored.storedEvidence(row.id());
        if (held.isEmpty()) {
          statement.setString(1, row.id());
          statement.setString(2, row.kind());
          statement.setString(3, row.description());
          statement.setString(4, row.source().toString());
          statement.setString(5, row.locator().orElse(null));
          statement.setString(6, row.retrieved().orElse(null));
          statement.setString(7, row.sha256().orElse(null));
          statement.setInt(8, row.heldInRepository());
          statement.executeUpdate();
        } else if (!held.get().equals(row))
          throw new UnstorablePaperException("the store holds the evidence " + row.id() + " as " + held.get() + ", and the paper has " + row + ": one id names one item");
      }
    }
  }

  private void paperRow(PaperRow row) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO paper (id, regime_id, category, title, court, matter, proponent, doc_date, "
        + "purpose_text, inquiry_text, denials_statement, verification, state) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
      statement.setString(1, row.id());
      statement.setString(2, row.regimeId());
      statement.setString(3, row.category());
      statement.setString(4, row.title());
      statement.setString(5, row.court().orElse(null));
      statement.setString(6, row.matter());
      statement.setString(7, row.proponent());
      statement.setString(8, row.docDate());
      statement.setString(9, row.purposeText());
      statement.setString(10, row.inquiryText().orElse(null));
      statement.setString(11, row.denialsStatement().orElse(null));
      statement.setString(12, row.verification());
      statement.setString(13, row.state());
      statement.executeUpdate();
    }
  }

  private void signers(List<SignerRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO signer (paper_id, kind, name, address, email, telephone) VALUES (?, ?, ?, ?, ?, ?)")) {
      for (SignerRow row : rows) {
        statement.setString(1, row.paperId());
        statement.setString(2, row.kind());
        statement.setString(3, row.name());
        statement.setString(4, row.address());
        statement.setString(5, row.email());
        statement.setString(6, row.telephone());
        statement.executeUpdate();
      }
    }
  }

  private void signatureRow(SignatureRow row) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO signature (paper_id, signed_on, content_sha256) VALUES (?, ?, ?)")) {
      statement.setString(1, row.paperId());
      statement.setString(2, row.signedOn());
      statement.setString(3, row.contentSha256());
      statement.executeUpdate();
    }
  }

  private void affidavitRow(AffidavitRow row) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO affidavit (paper_id, declarant, text) VALUES (?, ?, ?)")) {
      statement.setString(1, row.paperId());
      statement.setString(2, row.declarant());
      statement.setString(3, row.text());
      statement.executeUpdate();
    }
  }

  private void legal(List<LegalContentionRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES (?, ?, ?, ?, ?, ?)")) {
      for (LegalContentionRow row : rows) {
        statement.setString(1, row.id());
        statement.setString(2, row.paperId());
        statement.setInt(3, row.seq());
        statement.setString(4, row.kind());
        statement.setString(5, row.heading().orElse(null));
        statement.setString(6, row.text());
        statement.executeUpdate();
      }
    }
  }

  /** Writes the warrants, and the authorities of each under the number the database gave it. */
  private void warrants(List<WarrantRow> warrants, List<WarrantAuthorityRow> authorities) throws SQLException {
    Map<Long, Long> numbered = new HashMap<>();
    try (PreparedStatement statement = connection.prepareStatement(
        "INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES (?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
      for (WarrantRow warrant : warrants) {
        statement.setString(1, warrant.legalContentionId());
        statement.setString(2, warrant.kind());
        statement.setString(3, warrant.mode().orElse(null));
        statement.setString(4, warrant.argument().orElse(null));
        statement.executeUpdate();
        try (ResultSet keys = statement.getGeneratedKeys()) {
          keys.next();
          numbered.put(warrant.id(), keys.getLong(1));
        }
      }
    }
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO warrant_authority (warrant_id, authority_id) VALUES (?, ?)")) {
      for (WarrantAuthorityRow authority : authorities) {
        statement.setLong(1, numbered.get(authority.warrantId()));
        statement.setString(2, authority.authorityId());
        statement.executeUpdate();
      }
    }
  }

  private void facts(List<FactualContentionRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO factual_contention (id, paper_id, seq, text) VALUES (?, ?, ?, ?)")) {
      for (FactualContentionRow row : rows) {
        statement.setString(1, row.id());
        statement.setString(2, row.paperId());
        statement.setInt(3, row.seq());
        statement.setString(4, row.text());
        statement.executeUpdate();
      }
    }
  }

  private void factTopics(List<FactTopicRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO fact_topic (fact_id, topic) VALUES (?, ?)")) {
      for (FactTopicRow row : rows) {
        statement.setString(1, row.factId());
        statement.setString(2, row.topic());
        statement.executeUpdate();
      }
    }
  }

  private void factEvidence(List<FactEvidenceRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES (?, ?, ?)")) {
      for (FactEvidenceRow row : rows) {
        statement.setString(1, row.factId());
        statement.setString(2, row.evidenceId());
        statement.setString(3, row.derivation().orElse(null));
        statement.executeUpdate();
      }
    }
  }

  private void identifications(List<IdentificationRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(
        "INSERT INTO identification (fact_id, what, why_likely, plan, source_ref, source_href) VALUES (?, ?, ?, ?, ?, ?)")) {
      for (IdentificationRow row : rows) {
        statement.setString(1, row.factId());
        statement.setString(2, row.what().orElse(null));
        statement.setString(3, row.whyLikely().orElse(null));
        statement.setString(4, row.plan().orElse(null));
        statement.setString(5, row.sourceRef().orElse(null));
        statement.setString(6, row.sourceHref().map(URI::toString).orElse(null));
        statement.executeUpdate();
      }
    }
  }

  private void edges(List<SupportsEdgeRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES (?, ?, ?)")) {
      for (SupportsEdgeRow row : rows) {
        statement.setString(1, row.legalId());
        statement.setString(2, row.factId());
        statement.setString(3, row.basis());
        statement.executeUpdate();
      }
    }
  }

  private void references(List<ReferenceRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES (?, ?, ?)")) {
      for (ReferenceRow row : rows) {
        statement.setString(1, row.paperId());
        statement.setString(2, row.fromId());
        statement.setString(3, row.toId());
        statement.executeUpdate();
      }
    }
  }

  private void denials(List<DenialRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO denial (id, paper_id, denies, basis) VALUES (?, ?, ?, ?)")) {
      for (DenialRow row : rows) {
        statement.setString(1, row.id());
        statement.setString(2, row.paperId());
        statement.setString(3, row.denies());
        statement.setString(4, row.basis());
        statement.executeUpdate();
      }
    }
  }

  private void denialEvidence(List<DenialEvidenceRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO denial_evidence (denial_id, evidence_id, derivation) VALUES (?, ?, ?)")) {
      for (DenialEvidenceRow row : rows) {
        statement.setString(1, row.denialId());
        statement.setString(2, row.evidenceId());
        statement.setString(3, row.derivation().orElse(null));
        statement.executeUpdate();
      }
    }
  }

  private void denialIdentifications(List<DenialIdentificationRow> rows) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("INSERT INTO denial_identification (denial_id, what) VALUES (?, ?)")) {
      for (DenialIdentificationRow row : rows) {
        statement.setString(1, row.denialId());
        statement.setString(2, row.what());
        statement.executeUpdate();
      }
    }
  }
}
