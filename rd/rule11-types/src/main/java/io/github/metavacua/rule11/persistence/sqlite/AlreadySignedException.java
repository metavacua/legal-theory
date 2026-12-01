package io.github.metavacua.rule11.persistence.sqlite;

/** The paper is already signed: a signing is recorded once. Nothing was changed. */
public final class AlreadySignedException extends IllegalStateException {

  private static final long serialVersionUID = 1L;

  public AlreadySignedException(String message) {
    super(message);
  }
}
