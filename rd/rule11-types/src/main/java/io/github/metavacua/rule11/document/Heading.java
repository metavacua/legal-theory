package io.github.metavacua.rule11.document;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The heading of a part, section, subsection or paragraph: its numeral, if it has one, and its words. A heading that has both writes the numeral, one space, and the
 * words; it has at least one of the two. What a heading is made of is its components, so that nothing that reads a heading has to recover it from a position in a list or
 * from the text.
 *
 * @param numeral the label or the item number that begins the heading, if it has one
 * @param words   what follows the numeral and a space: the spans of the heading's words; none for a heading that is a numeral alone
 */
public record Heading(Optional<Numeral> numeral, List<Span> words) {

  public Heading {
    Objects.requireNonNull(numeral, "numeral");
    Objects.requireNonNull(words, "words");
    words = List.copyOf(words);
    if (numeral.isEmpty() && words.isEmpty()) throw new IllegalArgumentException("a heading has a numeral or words");
  }

  /** A heading that is words alone. */
  public static Heading of(Span... words) { return new Heading(Optional.empty(), List.of(words)); }

  /** A heading that is the rule's words alone. */
  public static Heading of(RuleWords words) { return of(RuleSpan.capitalised(words)); }

  /** A numbered heading in the rule's words: {@code (b)(2) Claims, defenses, and other legal contentions}. */
  public static Heading labelled(String label, RuleWords words) { return new Heading(Optional.of(new Numeral.Label(label)), List.of(RuleSpan.capitalised(words))); }

  /** The heading of an item: its number, and its words if it has any: {@code 3.}, or {@code 3. The title}. */
  public static Heading item(int number, Span... words) { return new Heading(Optional.of(new Numeral.Item(number)), List.of(words)); }

  /** The spans of the heading, in order: the numeral, the space that separates it from the words if there are words, and the words. */
  public List<Span> spans() {
    List<Span> spans = new ArrayList<>();
    numeral.ifPresent(spans::add);
    if (numeral.isPresent() && !words.isEmpty()) spans.add(Punctuation.SPACE);
    spans.addAll(words);
    return List.copyOf(spans);
  }

  /** The heading as running text: the numeral, a space, and the words. */
  public String text() { return spans().stream().map(Span::text).collect(Collectors.joining()); }
}
