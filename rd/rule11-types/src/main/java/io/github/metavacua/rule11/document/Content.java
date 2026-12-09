package io.github.metavacua.rule11.document;

import java.util.Objects;

import io.github.metavacua.rule11.shared.Statement;

/** Text that the author supplied, kept exactly as supplied. */
public record Content(Statement statement, Origin origin) implements Span {

  public Content {
    Objects.requireNonNull(statement, "statement");
    Objects.requireNonNull(origin, "origin");
  }

  @Override public String text() { return statement.text(); }
}
