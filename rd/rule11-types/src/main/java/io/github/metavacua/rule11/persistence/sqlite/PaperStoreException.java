package io.github.metavacua.rule11.persistence.sqlite;

/** The store failed: a connection could not be opened, a table is missing, the file is locked. It wraps what the database layer threw, so that callers of the port need not know the library. */
public final class PaperStoreException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public PaperStoreException(String message, Throwable cause) {
    super(message, cause);
  }
}
