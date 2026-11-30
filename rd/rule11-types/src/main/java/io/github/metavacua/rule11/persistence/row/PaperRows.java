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
                        List<FactualContentionRow> facts, List<FactEvidenceRow> factEvidence, List<IdentificationRow> identifications,
                        List<SupportsEdgeRow> edges,
                        List<DenialRow> denials, List<DenialEvidenceRow> denialEvidence, List<DenialIdentificationRow> denialIdentifications) {

  public PaperRows {
    Objects.requireNonNull(paper, "paper");
    signers = List.copyOf(signers);
    Objects.requireNonNull(signature, "signature");
    Objects.requireNonNull(affidavit, "affidavit");
    authorities = List.copyOf(authorities);
    evidence = List.copyOf(evidence);
    legal = List.copyOf(legal);
    warrants = List.copyOf(warrants);
    warrantAuthorities = List.copyOf(warrantAuthorities);
    facts = List.copyOf(facts);
    factEvidence = List.copyOf(factEvidence);
    identifications = List.copyOf(identifications);
    edges = List.copyOf(edges);
    denials = List.copyOf(denials);
    denialEvidence = List.copyOf(denialEvidence);
    denialIdentifications = List.copyOf(denialIdentifications);
  }
}
