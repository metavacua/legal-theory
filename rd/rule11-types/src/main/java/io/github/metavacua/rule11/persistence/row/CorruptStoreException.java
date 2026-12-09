package io.github.metavacua.rule11.persistence.row;

/**
 * Stored rows that are not a paper: a row that a constructor of the model refuses, a discriminator that names no alternative, a signed paper without a
 * signature, a reference to a row that is not there. The message says which row and why. Rows are never repaired or skipped on the way in.
 */
public final class CorruptStoreException extends IllegalStateException {

  private static final long serialVersionUID = 1L;

  public CorruptStoreException(String message) {
    super(message);
  }

  public CorruptStoreException(String message, Throwable cause) {
    super(message, cause);
  }
}
