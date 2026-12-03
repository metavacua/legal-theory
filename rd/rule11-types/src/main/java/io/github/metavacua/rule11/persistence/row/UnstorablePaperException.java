package io.github.metavacua.rule11.persistence.row;

/**
 * A paper that the model can hold and the store cannot: two different items of evidence with one id, the same authority twice in one warrant, a date outside the
 * years 0000 to 9999, a safe harbor that is not a whole number of days, a regime that the store does not know or holds differently, or anything else that a
 * constraint of the schema refuses. The store never changes a paper to make it fit; it refuses it and says why.
 */
public final class UnstorablePaperException extends IllegalArgumentException {

  private static final long serialVersionUID = 1L;

  public UnstorablePaperException(String message) {
    super(message);
  }

  public UnstorablePaperException(String message, Throwable cause) {
    super(message, cause);
  }
}
