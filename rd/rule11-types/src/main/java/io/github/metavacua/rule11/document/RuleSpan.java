package io.github.metavacua.rule11.document;

import java.util.Objects;

/** Words of the rule, set at the start of a sentence (capitalised) or in the middle of one. */
public record RuleSpan(RuleWords words, boolean capitalised) implements Span {

  public RuleSpan {
    Objects.requireNonNull(words, "words");
  }

  /** The words as they stand in the rule's sentence. */
  public static RuleSpan inline(RuleWords words) { return new RuleSpan(words, false); }

  /** The words with a capital letter, as a label or a heading. */
  public static RuleSpan capitalised(RuleWords words) { return new RuleSpan(words, true); }

  @Override public String text() { return capitalised ? words.capitalised() : words.fragment(); }
}
