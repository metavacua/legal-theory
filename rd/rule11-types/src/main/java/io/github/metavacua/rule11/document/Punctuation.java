package io.github.metavacua.rule11.document;

/** Punctuation, from a closed set. A document cannot carry words in a punctuation span. */
public enum Punctuation implements Span {
  SPACE(" "),
  STOP("."),
  COLON(":"),
  COLON_SPACE(": "),
  COMMA_SPACE(", "),
  SEMICOLON_SPACE("; "),
  SPACE_OPEN(" ("),
  CLOSE_STOP(")."),
  SPACE_DASH(" —"),
  /** The dash that the rule writes without spaces: {@code paper—whether}. */
  EM_DASH("—");

  private final String text;

  Punctuation(String text) { this.text = text; }

  @Override public String text() { return text; }
}
