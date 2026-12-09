package io.github.metavacua.rule11.persistence.row;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code authority}: a legal authority as an author cites it (Rule 11(b)(2), "warranted by existing law"). There is one row per authority id, shared by every
 * paper that cites it.
 *
 * @param url where the authority is, as a link, if the author gives a place: the column holds text, which the adapter parses as a URI
 */
public record AuthorityRow(String id, String kind, String citation, Optional<URI> url) {

  public AuthorityRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(citation, "citation");
    Objects.requireNonNull(url, "url");
  }
}
