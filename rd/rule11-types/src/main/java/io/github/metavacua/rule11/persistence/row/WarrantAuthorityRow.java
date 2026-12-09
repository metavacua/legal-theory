package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/** A row of the table {@code warrant_authority}: an authority of an existing-law warrant, or an anchor of an argument. Rows are read in the order they were written. */
public record WarrantAuthorityRow(long warrantId, String authorityId) {

  public WarrantAuthorityRow {
    Objects.requireNonNull(authorityId, "authorityId");
  }
}
