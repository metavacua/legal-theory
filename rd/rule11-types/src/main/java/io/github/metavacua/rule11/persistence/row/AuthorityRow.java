package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;
import java.util.Optional;

/** A row of the table {@code authority}: a legal authority as an author cites it (Rule 11(b)(2), "warranted by existing law"). There is one row per authority id, shared by every paper that cites it. */
public record AuthorityRow(String id, String kind, String citation, Optional<String> url) {

  public AuthorityRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(citation, "citation");
    Objects.requireNonNull(url, "url");
  }
}
