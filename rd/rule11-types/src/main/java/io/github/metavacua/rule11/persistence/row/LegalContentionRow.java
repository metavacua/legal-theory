package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code legal_contention}: a claim, a defense or another legal contention (Rule 11(b)(2)).
 *
 * @param seq the contention's number in the paper
 * @param heading a short statement of the contention, if the author gave one
 */
public record LegalContentionRow(String id, String paperId, int seq, String kind, Optional<String> heading, String text) {

  public LegalContentionRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(heading, "heading");
    Objects.requireNonNull(text, "text");
  }
}
