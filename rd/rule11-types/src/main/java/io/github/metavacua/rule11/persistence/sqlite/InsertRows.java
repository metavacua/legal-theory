package io.github.metavacua.rule11.persistence.sqlite;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.mapper.reflect.ConstructorMapper;

import io.github.metavacua.rule11.persistence.row.AuthorityRow;
import io.github.metavacua.rule11.persistence.row.EvidenceRow;
import io.github.metavacua.rule11.persistence.row.PaperRow;
import io.github.metavacua.rule11.persistence.row.PaperRows;
import io.github.metavacua.rule11.persistence.row.RegimeExcludedCategoryRow;
import io.github.metavacua.rule11.persistence.row.RegimeRow;
import io.github.metavacua.rule11.persistence.row.RegimeRows;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;
import io.github.metavacua.rule11.persistence.row.WarrantAuthorityRow;
import io.github.metavacua.rule11.persistence.row.WarrantRow;

/**
 * Writes the rows of one paper through a JDBI handle that is inside a transaction, in the order the foreign keys need. It never overwrites: a paper that is
 * already stored is refused, and so is an authority, an item of evidence or a regime that is stored with other content than the paper gives it (they are shared
 * between papers, one row per id). Rows that the database numbers itself (signers, warrants, identifications) are written without a number, and a warrant's
 * authorities are written under the number the database gave it.
 */
final class InsertRows {

  private final Handle handle;

  InsertRows(Handle handle) {
    this.handle = handle;
  }

  void paper(PaperRows rows, RegimeRows regime) {
    regime(regime);   // the first statement is a write, so the transaction takes the write lock before it reads anything
    PaperRow paper = rows.paper();
    int stored = handle.createQuery("SELECT count(*) FROM paper WHERE id = :id").bind("id", paper.id()).mapTo(int.class).one();
    if (stored != 0) throw new DuplicatePaperException("a paper with the id " + paper.id() + " is already stored: saving does not overwrite");

    for (AuthorityRow authority : rows.authorities()) authority(authority);
    for (EvidenceRow evidence : rows.evidence()) evidence(evidence);

    insert("INSERT INTO paper (id, regime_id, category, title, court, matter, proponent, doc_date, provenance_note, purpose_text, denials_statement, "
        + "verification, state) VALUES (:id, :regimeId, :category, :title, :court, :matter, :proponent, :docDate, :provenanceNote, :purposeText, "
        + ":denialsStatement, :verification, :state)", paper);
    rows.signers().forEach(r -> insert("INSERT INTO signer (paper_id, kind, name, address, email, telephone) "
        + "VALUES (:paperId, :kind, :name, :address, :email, :telephone)", r));
    rows.signature().ifPresent(r -> insert("INSERT INTO signature (paper_id, signed_on, content_sha256) VALUES (:paperId, :signedOn, :contentSha256)", r));
    rows.affidavit().ifPresent(r -> insert("INSERT INTO affidavit (paper_id, declarant, text) VALUES (:paperId, :declarant, :text)", r));

    rows.legal().forEach(r -> insert("INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES (:id, :paperId, :seq, :kind, :heading, :text)", r));
    warrants(rows.warrants(), rows.warrantAuthorities());

    rows.facts().forEach(r -> insert("INSERT INTO factual_contention (id, paper_id, seq, topic, text) VALUES (:id, :paperId, :seq, :topic, :text)", r));
    rows.factEvidence().forEach(r -> insert("INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES (:factId, :evidenceId, :derivation)", r));
    rows.identifications().forEach(r -> insert("INSERT INTO identification (fact_id, what, why_likely, plan, source_ref, source_href) "
        + "VALUES (:factId, :what, :whyLikely, :plan, :sourceRef, :sourceHref)", r));
    rows.edges().forEach(r -> insert("INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES (:legalId, :factId, :basis)", r));

    rows.denials().forEach(r -> insert("INSERT INTO denial (id, paper_id, denies, basis) VALUES (:id, :paperId, :denies, :basis)", r));
    rows.denialEvidence().forEach(r -> insert("INSERT INTO denial_evidence (denial_id, evidence_id, derivation) VALUES (:denialId, :evidenceId, :derivation)", r));
    rows.denialIdentifications().forEach(r -> insert("INSERT INTO denial_identification (denial_id, what, why_likely, plan) "
        + "VALUES (:denialId, :what, :whyLikely, :plan)", r));
  }

  /** Writes the regime if the store has none with this id, and otherwise requires the stored regime to be the one the paper names. */
  private void regime(RegimeRows regime) {
    RegimeRow row = regime.regime();
    int written = handle.createUpdate("INSERT OR IGNORE INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) "
        + "VALUES (:id, :improperPurposeScope, :safeHarborDays, :sourceStatus)").bindMethods(row).execute();
    if (written == 1) {
      regime.excluded().forEach(r -> insert("INSERT INTO regime_excluded_category (regime_id, category) VALUES (:regimeId, :category)", r));
      return;
    }
    RegimeRow stored = handle.createQuery("SELECT id, improper_purpose_scope, safe_harbor_days, source_status FROM regime WHERE id = :id").bind("id", row.id())
        .map(ConstructorMapper.of(RegimeRow.class)).one();
    List<RegimeExcludedCategoryRow> storedExcluded = handle.createQuery("SELECT regime_id, category FROM regime_excluded_category WHERE regime_id = :id ORDER BY category")
        .bind("id", row.id()).map(ConstructorMapper.of(RegimeExcludedCategoryRow.class)).list();
    if (!stored.equals(row) || !storedExcluded.equals(regime.excluded()))
      throw new UnstorablePaperException("the store holds the regime " + row.id() + " as " + stored + " excluding " + storedExcluded
          + ", and the regime the paper names is " + row + " excluding " + regime.excluded());
  }

  private void authority(AuthorityRow row) {
    Optional<AuthorityRow> stored = handle.createQuery("SELECT id, kind, citation, url FROM authority WHERE id = :id").bind("id", row.id())
        .map(ConstructorMapper.of(AuthorityRow.class)).findOne();
    if (stored.isEmpty()) insert("INSERT INTO authority (id, kind, citation, url) VALUES (:id, :kind, :citation, :url)", row);
    else if (!stored.get().equals(row))
      throw new UnstorablePaperException("the store holds the authority " + row.id() + " as " + stored.get() + ", and the paper has " + row + ": one id names one authority");
  }

  private void evidence(EvidenceRow row) {
    Optional<EvidenceRow> stored = handle.createQuery("SELECT id, kind, description, source, locator, retrieved, sha256, held_in_repository FROM evidence WHERE id = :id")
        .bind("id", row.id()).map(ConstructorMapper.of(EvidenceRow.class)).findOne();
    if (stored.isEmpty())
      insert("INSERT INTO evidence (id, kind, description, source, locator, retrieved, sha256, held_in_repository) "
          + "VALUES (:id, :kind, :description, :source, :locator, :retrieved, :sha256, :heldInRepository)", row);
    else if (!stored.get().equals(row))
      throw new UnstorablePaperException("the store holds the evidence " + row.id() + " as " + stored.get() + ", and the paper has " + row + ": one id names one item");
  }

  /** Writes the warrants, and the authorities of each under the number the database gave it. */
  private void warrants(List<WarrantRow> warrants, List<WarrantAuthorityRow> authorities) {
    Map<Long, Long> numbered = new HashMap<>();
    for (WarrantRow warrant : warrants) {
      insert("INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES (:legalContentionId, :kind, :mode, :argument)", warrant);
      numbered.put(warrant.id(), handle.createQuery("SELECT last_insert_rowid()").mapTo(long.class).one());
    }
    for (WarrantAuthorityRow authority : authorities)
      insert("INSERT INTO warrant_authority (warrant_id, authority_id) VALUES (:warrantId, :authorityId)",
          new WarrantAuthorityRow(numbered.get(authority.warrantId()), authority.authorityId()));
  }

  private void insert(String sql, Object row) {
    handle.createUpdate(sql).bindMethods(row).execute();
  }
}
