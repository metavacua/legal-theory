package io.github.metavacua.rule11.shared;

import java.util.Objects;

/** Text that an author supplied, kept exactly as supplied: a contention, an argument, a purpose, a title. It is never empty. */
public record Statement(String text) {

  public Statement {
    Objects.requireNonNull(text, "text");
    if (text.isBlank()) throw new IllegalArgumentException("a statement must not be blank");
    XmlChars.requireLegal(text);
  }

  public static Statement of(String text) { return new Statement(text); }

  /** Whether this statement already says what {@code other} says: {@code other}, without a final full stop, occurs in this text. */
  public boolean alreadyStates(Statement other) { return text.contains(other.text().strip().replaceAll("\\.$", "")); }

  @Override
  public String toString() { return text; }
}
