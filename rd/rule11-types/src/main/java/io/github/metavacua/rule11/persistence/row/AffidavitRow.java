package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code affidavit}: who declares and what is declared, for a paper that is verified or accompanied by an affidavit (Rule 11(a)). */
public record AffidavitRow(String paperId, String declarant, String text) {

  public AffidavitRow {
    Objects.requireNonNull(paperId, "paperId");
    Objects.requireNonNull(declarant, "declarant");
    Objects.requireNonNull(text, "text");
  }
}
