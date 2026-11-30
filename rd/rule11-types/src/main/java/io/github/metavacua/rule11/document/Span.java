package io.github.metavacua.rule11.document;

/**
 * A span of text, and where its words come from. There are five sources and no other:
 * <ul>
 * <li>{@link RuleSpan}: words of the rule itself, from the closed vocabulary {@link RuleWords};</li>
 * <li>{@link Content}: text the author supplied, copied unchanged;</li>
 * <li>{@link Datum}: a value formatted from a typed object (a date, a citation, an item of evidence);</li>
 * <li>{@link Numeral}: a subdivision label or an item number;</li>
 * <li>{@link Punctuation}: punctuation, from a closed set.</li>
 * </ul>
 * So there is no free text in a document: a document says what the rule says, what the record holds, and nothing about itself.
 */
public sealed interface Span permits RuleSpan, Content, Datum, Numeral, Punctuation {

  /** The text of the span. */
  String text();
}
