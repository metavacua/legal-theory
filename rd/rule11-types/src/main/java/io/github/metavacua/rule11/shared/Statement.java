package io.github.metavacua.rule11.shared;

import java.util.Objects;

/** Text that an author supplied, kept exactly as supplied: a contention, an argument, a purpose, a title. It is never empty. */
public record Statement(String text) {

  public Statement {
    Checks.nonBlank(text, "a statement");
  }

  public static Statement of(String text) { return new Statement(text); }

  /**
   * Whether this statement already says what {@code other} says: {@code other}, without a final full stop, occurs in this text. What is left of {@code other}
   * when its full stop is taken away may be nothing (it was only a full stop), and nothing is not said by every text: that is not already stated.
   */
  public boolean alreadyStates(Statement other) {
    String said = other.text().strip().replaceAll("\\.$", "");
    return !said.isEmpty() && text.contains(said);
  }

  @Override
  public String toString() { return text; }
}
