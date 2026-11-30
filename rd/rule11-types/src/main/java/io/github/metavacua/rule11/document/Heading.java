package io.github.metavacua.rule11.document;

import java.util.Objects;

import io.github.metavacua.rule11.shared.NonEmpty;

/** The heading of a part, section, subsection or paragraph: its numeral and its words. */
public record Heading(NonEmpty<Span> spans) {

  public Heading {
    Objects.requireNonNull(spans, "spans");
  }

  public static Heading of(Span first, Span... rest) { return new Heading(NonEmpty.of(first, rest)); }

  /** A numbered heading in the rule's words: {@code (b)(2) Claims, defenses, and other legal contentions}. */
  public static Heading labelled(String label, RuleWords words) { return of(Numeral.label(label), Punctuation.SPACE, RuleSpan.capitalised(words)); }

  /** A heading that is the rule's words alone. */
  public static Heading of(RuleWords words) { return of(RuleSpan.capitalised(words)); }

  public String text() {
    StringBuilder sb = new StringBuilder();
    for (Span s : spans) sb.append(s.text());
    return sb.toString();
  }

  /** The numeral at the start of the heading, if it starts with one. */
  public java.util.Optional<Numeral> numeral() { return spans.head() instanceof Numeral n ? java.util.Optional.of(n) : java.util.Optional.empty(); }
}
