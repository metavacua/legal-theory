package io.github.metavacua.rule11.persistence.row;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code evidence}: an item of evidence as its author describes and locates it (Rule 11(b)(3), "evidentiary support"). There is one row per
 * evidence id, shared by every paper and every contention that cites it.
 *
 * @param source where the item is, as a link: the column holds text, which the adapter parses as a URI and refuses, naming the link, if it is not one
 * @param locator where in the source the evidence is, if the author says
 * @param retrieved the date the item was read, if the author says
 * @param sha256 the digest of the item's content, if there is one
 * @param heldInRepository 1 if the repository holds a copy of the item, 0 if it does not
 */
public record EvidenceRow(String id, String kind, String description, URI source, Optional<String> locator, Optional<String> retrieved, Optional<String> sha256,
                          int heldInRepository) {

  public EvidenceRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(description, "description");
    Objects.requireNonNull(source, "source");
    Objects.requireNonNull(locator, "locator");
    Objects.requireNonNull(retrieved, "retrieved");
    Objects.requireNonNull(sha256, "sha256");
  }
}
