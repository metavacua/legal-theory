package io.github.metavacua.rule11.shared;

/** Text that an author supplied, kept exactly as supplied: a contention, an argument, a purpose, a title. It is never empty. */
public record Statement(String text) {

  public Statement {
    Checks.nonBlank(text, "a statement");
  }

  public static Statement of(String text) { return new Statement(text); }

  /**
   * Whether this statement and {@code other} are the same sentence, as a whole: the same text once each is normalised, which is to say that white space (a run of
   * it, of any kind that {@link Checks#nonBlank} counts) is one space, the white space at either end is gone, and one final full stop is left out. A part of a
   * sentence is not the sentence: {@code "Section 2"} is not the sentence {@code "Section 2.1 of the terms."}. What is left of a statement that is only a full stop
   * is nothing, and nothing has said nothing: it is the same sentence as none, itself included.
   */
  public boolean sameSentenceAs(Statement other) {
    String said = sentence(text);
    return !said.isEmpty() && said.equals(sentence(other.text));
  }

  private static String sentence(String text) {
    String normalised = text.replaceAll("[\\p{javaWhitespace}\\p{Z}]+", " ").strip();
    return normalised.endsWith(".") ? normalised.substring(0, normalised.length() - 1).strip() : normalised;
  }

  @Override
  public String toString() { return text; }
}
