package io.github.metavacua.rule11.persistence.row;

import java.util.Objects;

/**
 * A row of the table {@code identification}: one "specific identification" of a factual contention that will likely have evidentiary support after further
 * investigation or discovery (Rule 11(b)(3)).
 *
 * @param id the database's own number, which gives the order of the identifications; the adapter does not write it
 * @param whyLikely why support is likely, or {@link StoredDetail#NOT_STATED} if the signer does not say
 * @param plan the investigation or discovery that will be made, or {@link StoredDetail#NOT_STATED} if the signer does not say
 * @param sourceRef where the identification is made, as a label; empty if no source is given. The rows of one anticipated contention agree
 * @param sourceHref the file of the source, empty if there is none
 */
public record IdentificationRow(long id, String factId, String what, String whyLikely, String plan, String sourceRef, String sourceHref) {

  public IdentificationRow {
    Objects.requireNonNull(factId, "factId");
    Objects.requireNonNull(what, "what");
    Objects.requireNonNull(whyLikely, "whyLikely");
    Objects.requireNonNull(plan, "plan");
    Objects.requireNonNull(sourceRef, "sourceRef");
    Objects.requireNonNull(sourceHref, "sourceHref");
  }
}
