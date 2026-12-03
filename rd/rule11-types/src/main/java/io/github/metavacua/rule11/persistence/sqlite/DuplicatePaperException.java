package io.github.metavacua.rule11.persistence.sqlite;

/** A paper with this id is already stored. Saving never overwrites: nothing was changed. */
public final class DuplicatePaperException extends IllegalStateException {

  private static final long serialVersionUID = 1L;

  public DuplicatePaperException(String message) {
    super(message);
  }
}
