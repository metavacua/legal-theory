package io.github.metavacua.rule11.persistence.row;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

/**
 * A row of the table {@code identification}: the specific identification of a factual contention that will likely have evidentiary support after further
 * investigation or discovery (Rule 11(b)(3)). There is one row for each such contention, and the row is the identification: a contention has evidentiary support or
 * is specifically so identified, so a contention that has rows of {@code fact_evidence} has none here.
 *
 * @param what what is identified, if the contention's own text does not say it and the signer does
 * @param whyLikely why support is likely, if the signer says
 * @param plan the investigation or discovery that will be made, if the signer says
 * @param sourceRef where the identification is made, as a label, if a source is given
 * @param sourceHref the link to the file of the source, if there is one: the column holds text, which the adapter parses as a URI
 */
public record IdentificationRow(String factId, Optional<String> what, Optional<String> whyLikely, Optional<String> plan, Optional<String> sourceRef,
                                Optional<URI> sourceHref) {

  public IdentificationRow {
    Objects.requireNonNull(factId, "factId");
    Objects.requireNonNull(what, "what");
    Objects.requireNonNull(whyLikely, "whyLikely");
    Objects.requireNonNull(plan, "plan");
    Objects.requireNonNull(sourceRef, "sourceRef");
    Objects.requireNonNull(sourceHref, "sourceHref");
  }
}
