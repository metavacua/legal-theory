package io.github.metavacua.rule11.rule;

import java.util.Objects;

/**
 * One row of {@code spec/rule11-outline.tsv}: a clause or phrase of Rule 11, verbatim, with the disposition that says how the model treats it.
 * This is test code; it reads the outline as the file states it, independently of {@link ProvisionId}, so that the two can be compared.
 */
public record OutlineRow(String id, Disposition disposition, String phrase, String note) {

  public OutlineRow {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(disposition, "disposition");
    Objects.requireNonNull(phrase, "phrase");
    Objects.requireNonNull(note, "note");
  }
}
