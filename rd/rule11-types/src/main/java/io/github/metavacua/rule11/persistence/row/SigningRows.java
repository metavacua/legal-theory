package io.github.metavacua.rule11.persistence.row;

import java.util.List;
import java.util.Objects;

/**
 * The rows that record the signing of a paper that is stored unsigned: the signers, in order, and the signature. The state of the paper, which changes with them, is
 * the one column of the paper's own row that the adapter updates.
 */
public record SigningRows(String paperId, List<SignerRow> signers, SignatureRow signature) {

  public SigningRows {
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(signers, "signers");
    signers = List.copyOf(signers);
    Objects.requireNonNull(signature, "signature");
  }
}
