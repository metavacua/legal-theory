package io.github.metavacua.rule11.persistence.sqlite;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.mapper.reflect.ConstructorMapper;

import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.persistence.row.AffidavitRow;
import io.github.metavacua.rule11.persistence.row.AuthorityRow;
import io.github.metavacua.rule11.persistence.row.DenialEvidenceRow;
import io.github.metavacua.rule11.persistence.row.DenialIdentificationRow;
import io.github.metavacua.rule11.persistence.row.DenialRow;
import io.github.metavacua.rule11.persistence.row.EvidenceRow;
import io.github.metavacua.rule11.persistence.row.FactEvidenceRow;
import io.github.metavacua.rule11.persistence.row.FactualContentionRow;
import io.github.metavacua.rule11.persistence.row.IdentificationRow;
import io.github.metavacua.rule11.persistence.row.LegalContentionRow;
import io.github.metavacua.rule11.persistence.row.PaperRow;
import io.github.metavacua.rule11.persistence.row.PaperRows;
import io.github.metavacua.rule11.persistence.row.SignatureRow;
import io.github.metavacua.rule11.persistence.row.SignerRow;
import io.github.metavacua.rule11.persistence.row.SupportsEdgeRow;
import io.github.metavacua.rule11.persistence.row.WarrantAuthorityRow;
import io.github.metavacua.rule11.persistence.row.WarrantRow;

/**
 * Reads the rows of one paper through a JDBI handle, in the order of the paper: rows that have an order are read by their rowid (the order they were inserted
 * in), so that a load is deterministic. It maps rows to the row records and decides nothing about them: {@code RowsToPaper} does.
 */
final class SelectRows {

  private static final String PAPER = "SELECT id, regime_id, category, title, court, matter, proponent, doc_date, provenance_note, purpose_text, "
      + "denials_statement, verification, state FROM paper WHERE id = :paper";
  private static final String SIGNERS = "SELECT id, paper_id, kind, name, address, email, telephone FROM signer WHERE paper_id = :paper ORDER BY id";
  private static final String SIGNATURE = "SELECT paper_id, signed_on, content_sha256 FROM signature WHERE paper_id = :paper";
  private static final String AFFIDAVIT = "SELECT paper_id, declarant, text FROM affidavit WHERE paper_id = :paper";
  private static final String LEGAL = "SELECT id, paper_id, seq, kind, heading, text FROM legal_contention WHERE paper_id = :paper ORDER BY rowid";
  private static final String WARRANTS = "SELECT w.id, w.legal_contention_id, w.kind, w.mode, w.argument FROM warrant w "
      + "JOIN legal_contention c ON c.id = w.legal_contention_id WHERE c.paper_id = :paper ORDER BY w.id";
  private static final String WARRANT_AUTHORITIES = "SELECT a.warrant_id, a.authority_id FROM warrant_authority a "
      + "JOIN warrant w ON w.id = a.warrant_id JOIN legal_contention c ON c.id = w.legal_contention_id WHERE c.paper_id = :paper ORDER BY a.rowid";
  private static final String AUTHORITIES = "SELECT id, kind, citation, url FROM authority WHERE id IN ("
      + "SELECT a.authority_id FROM warrant_authority a JOIN warrant w ON w.id = a.warrant_id JOIN legal_contention c ON c.id = w.legal_contention_id "
      + "WHERE c.paper_id = :paper) ORDER BY id";
  private static final String FACTS = "SELECT id, paper_id, seq, topic, text FROM factual_contention WHERE paper_id = :paper ORDER BY rowid";
  private static final String FACT_EVIDENCE = "SELECT e.fact_id, e.evidence_id, e.derivation FROM fact_evidence e "
      + "JOIN factual_contention f ON f.id = e.fact_id WHERE f.paper_id = :paper ORDER BY e.rowid";
  private static final String IDENTIFICATIONS = "SELECT i.id, i.fact_id, i.what, i.why_likely, i.plan, i.source_ref, i.source_href FROM identification i "
      + "JOIN factual_contention f ON f.id = i.fact_id WHERE f.paper_id = :paper ORDER BY i.id";
  private static final String EVIDENCE = "SELECT id, kind, description, source, locator, retrieved, sha256, held_in_repository FROM evidence WHERE id IN ("
      + "SELECT e.evidence_id FROM fact_evidence e JOIN factual_contention f ON f.id = e.fact_id WHERE f.paper_id = :paper "
      + "UNION SELECT e.evidence_id FROM denial_evidence e JOIN denial d ON d.id = e.denial_id WHERE d.paper_id = :paper) ORDER BY id";
  // a link belongs to the paper if either of its ends does, so that a link across two papers is not left out of the paper it breaks
  private static final String EDGES = "SELECT legal_id, fact_id, basis FROM supports_edge "
      + "WHERE legal_id IN (SELECT id FROM legal_contention WHERE paper_id = :paper) OR fact_id IN (SELECT id FROM factual_contention WHERE paper_id = :paper) "
      + "ORDER BY rowid";
  private static final String DENIALS = "SELECT id, paper_id, denies, basis FROM denial WHERE paper_id = :paper ORDER BY rowid";
  private static final String DENIAL_EVIDENCE = "SELECT e.denial_id, e.evidence_id, e.derivation FROM denial_evidence e "
      + "JOIN denial d ON d.id = e.denial_id WHERE d.paper_id = :paper ORDER BY e.rowid";
  private static final String DENIAL_IDENTIFICATIONS = "SELECT i.denial_id, i.what, i.why_likely, i.plan FROM denial_identification i "
      + "JOIN denial d ON d.id = i.denial_id WHERE d.paper_id = :paper ORDER BY i.rowid";

  private final Handle handle;

  SelectRows(Handle handle) {
    this.handle = handle;
  }

  /** The rows of the paper with this id, or nothing if the store has no such paper. */
  Optional<PaperRows> paper(PaperId id) {
    Optional<PaperRow> paper = handle.createQuery(PAPER).bind("paper", id.value()).map(ConstructorMapper.of(PaperRow.class)).findOne();
    if (paper.isEmpty()) return Optional.empty();
    return Optional.of(new PaperRows(paper.get(), list(SIGNERS, id, SignerRow.class), one(SIGNATURE, id, SignatureRow.class), one(AFFIDAVIT, id, AffidavitRow.class),
        list(AUTHORITIES, id, AuthorityRow.class), list(EVIDENCE, id, EvidenceRow.class), list(LEGAL, id, LegalContentionRow.class),
        list(WARRANTS, id, WarrantRow.class), list(WARRANT_AUTHORITIES, id, WarrantAuthorityRow.class), list(FACTS, id, FactualContentionRow.class),
        list(FACT_EVIDENCE, id, FactEvidenceRow.class), list(IDENTIFICATIONS, id, IdentificationRow.class), list(EDGES, id, SupportsEdgeRow.class),
        list(DENIALS, id, DenialRow.class), list(DENIAL_EVIDENCE, id, DenialEvidenceRow.class),
        list(DENIAL_IDENTIFICATIONS, id, DenialIdentificationRow.class)));
  }

  /** The ids of the factual contentions of the paper that carry any of the topics. A contention without a topic carries none, so the empty topic names nothing. */
  Set<FactId> factsOnTopics(PaperId id, Set<String> topics) {
    List<String> named = topics.stream().filter(topic -> !topic.isEmpty()).distinct().toList();
    if (named.isEmpty()) return Set.of();
    return handle.createQuery("SELECT id FROM factual_contention WHERE paper_id = :paper AND topic IN (<topics>) ORDER BY rowid")
        .bind("paper", id.value()).bindList("topics", named).mapTo(String.class).list().stream().map(FactId::new).collect(Collectors.toUnmodifiableSet());
  }

  private <T> List<T> list(String sql, PaperId id, Class<T> row) {
    return handle.createQuery(sql).bind("paper", id.value()).map(ConstructorMapper.of(row)).list();
  }

  private <T> Optional<T> one(String sql, PaperId id, Class<T> row) {
    return handle.createQuery(sql).bind("paper", id.value()).map(ConstructorMapper.of(row)).findOne();
  }
}
