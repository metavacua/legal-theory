package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/**
 * A row of the table {@code denial}: a denial of a factual contention (Rule 11(b)(4)).
 *
 * @param basis {@code WARRANTED_ON_EVIDENCE} or {@code BELIEF_OR_LACK_OF_INFORMATION}
 */
public record DenialRow(String id, String paperId, String denies, String basis) {

  public DenialRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(denies, "denies");
    Objects.requireNonNull(basis, "basis");
  }
}
