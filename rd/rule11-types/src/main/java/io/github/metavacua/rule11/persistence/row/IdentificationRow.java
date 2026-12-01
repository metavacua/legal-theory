package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code identification}: one "specific identification" of a factual contention that will likely have evidentiary support after further
 * investigation or discovery (Rule 11(b)(3)).
 *
 * @param id the database's own number, which gives the order of the identifications; the adapter does not write it
 * @param whyLikely why support is likely, if the signer says
 * @param plan the investigation or discovery that will be made, if the signer says
 * @param sourceRef where the identification is made, as a label, if a source is given. The rows of one anticipated contention agree
 * @param sourceHref the file of the source, if there is one
 */
public record IdentificationRow(long id, String factId, String what, Optional<String> whyLikely, Optional<String> plan, Optional<String> sourceRef,
                                Optional<String> sourceHref) {

  public IdentificationRow {
    Objects.requireNonNull(factId, "factId");
    Objects.requireNonNull(what, "what");
    Objects.requireNonNull(whyLikely, "whyLikely");
    Objects.requireNonNull(plan, "plan");
    Objects.requireNonNull(sourceRef, "sourceRef");
    Objects.requireNonNull(sourceHref, "sourceHref");
  }
}
