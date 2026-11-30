package io.github.metavacua.rule11.document;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** The heading of a part, section, subsection or paragraph: its numeral and its words. */
public record Heading(List<Span> spans) {

  public Heading {
    Objects.requireNonNull(spans, "spans");
    spans = List.copyOf(spans);
    if (spans.isEmpty()) throw new IllegalArgumentException("a heading has at least one span");
  }

  public static Heading of(Span... spans) { return new Heading(List.of(spans)); }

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
  public Optional<Numeral> numeral() { return spans.getFirst() instanceof Numeral n ? Optional.of(n) : Optional.empty(); }
}
