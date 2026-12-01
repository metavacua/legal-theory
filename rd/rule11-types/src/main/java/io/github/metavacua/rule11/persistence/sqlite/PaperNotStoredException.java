package io.github.metavacua.rule11.persistence.sqlite;

import java.util.NoSuchElementException;

/** No paper with this id is stored, so there is none to record the signing of. Nothing was changed. */
public final class PaperNotStoredException extends NoSuchElementException {

  private static final long serialVersionUID = 1L;

  public PaperNotStoredException(String message) {
    super(message);
  }
}
