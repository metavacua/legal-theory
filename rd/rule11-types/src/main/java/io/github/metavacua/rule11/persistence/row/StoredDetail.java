package io.github.metavacua.rule11.persistence.row;

import io.github.metavacua.rule11.domain.factual.Detail;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The boundary between the model's {@link Detail} and the store's text. A detail that the signer does not state is {@link Detail.NotStated} in the model,
 * which is not text; the store, whose columns cannot be empty, holds the sentinel {@value #NOT_STATED} for it. Inside the model the sentinel does not exist,
 * so a detail that the signer states in exactly those words cannot be stored: it would come back as not stated.
 */
public final class StoredDetail {

  /** The text that the database holds for a detail the signer did not state. */
  public static final String NOT_STATED = "not stated in the source";

  private StoredDetail() { }

  /** The detail that a column holds: the sentinel is {@link Detail.NotStated}, any other text is stated. */
  public static Detail read(String column, String text) {
    if (text.equals(NOT_STATED)) return new Detail.NotStated();
    try {
      return new Detail.Stated(Statement.of(text));
    } catch (IllegalArgumentException e) {
      throw new CorruptStoreException(column + ": " + e.getMessage(), e);
    }
  }

  /** The text that a column holds for a detail. */
  public static String write(String column, Detail detail) {
    return switch (detail) {
      case Detail.NotStated n -> NOT_STATED;
      case Detail.Stated s -> {
        if (s.text().text().equals(NOT_STATED))
          throw new UnstorablePaperException(column + " states '" + NOT_STATED + "', which is the store's sentinel for a detail that is not stated");
        yield s.text().text();
      }
    };
  }
}
