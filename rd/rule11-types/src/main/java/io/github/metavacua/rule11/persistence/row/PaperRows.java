package io.github.metavacua.rule11.persistence.row;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Every row of one paper: its own, those of its contentions, warrants, denials and signers, and the authorities and items of evidence that they cite (which the
 * store shares between papers). Lists are in the order the rows are read in, which is the order of the paper. On the way out the ids of rows that the database
 * numbers itself ({@link WarrantRow#id}) are positions, and the adapter replaces them.
 */
public record PaperRows(PaperRow paper, List<SignerRow> signers, Optional<SignatureRow> signature, Optional<AffidavitRow> affidavit,
                        List<AuthorityRow> authorities, List<EvidenceRow> evidence,
                        List<LegalContentionRow> legal, List<WarrantRow> warrants, List<WarrantAuthorityRow> warrantAuthorities,
                        List<FactualContentionRow> facts, List<FactTopicRow> factTopics, List<FactEvidenceRow> factEvidence, List<IdentificationRow> identifications,
                        List<SupportsEdgeRow> edges, List<ReferenceRow> references,
                        List<DenialRow> denials, List<DenialEvidenceRow> denialEvidence, List<DenialIdentificationRow> denialIdentifications) {

  public PaperRows {
    Objects.requireNonNull(paper, "paper");
    Objects.requireNonNull(signers, "signers");
    signers = List.copyOf(signers);
    Objects.requireNonNull(signature, "signature");
    Objects.requireNonNull(affidavit, "affidavit");
    Objects.requireNonNull(authorities, "authorities");
    authorities = List.copyOf(authorities);
    Objects.requireNonNull(evidence, "evidence");
    evidence = List.copyOf(evidence);
    Objects.requireNonNull(legal, "legal");
    legal = List.copyOf(legal);
    Objects.requireNonNull(warrants, "warrants");
    warrants = List.copyOf(warrants);
    Objects.requireNonNull(warrantAuthorities, "warrantAuthorities");
    warrantAuthorities = List.copyOf(warrantAuthorities);
    Objects.requireNonNull(facts, "facts");
    facts = List.copyOf(facts);
    Objects.requireNonNull(factTopics, "factTopics");
    factTopics = List.copyOf(factTopics);
    Objects.requireNonNull(factEvidence, "factEvidence");
    factEvidence = List.copyOf(factEvidence);
    Objects.requireNonNull(identifications, "identifications");
    identifications = List.copyOf(identifications);
    Objects.requireNonNull(edges, "edges");
    edges = List.copyOf(edges);
    Objects.requireNonNull(references, "references");
    references = List.copyOf(references);
    Objects.requireNonNull(denials, "denials");
    denials = List.copyOf(denials);
    Objects.requireNonNull(denialEvidence, "denialEvidence");
    denialEvidence = List.copyOf(denialEvidence);
    Objects.requireNonNull(denialIdentifications, "denialIdentifications");
    denialIdentifications = List.copyOf(denialIdentifications);
  }
}
