package io.github.metavacua.rule11.shared;

/** Text that an author supplied, kept exactly as supplied: a contention, an argument, a purpose, a title. It is never empty. */
public record Statement(String text) {

  public Statement {
    Checks.nonBlank(text, "a statement");
  }

  public static Statement of(String text) { return new Statement(text); }

  @Override
  public String toString() { return text; }
}
