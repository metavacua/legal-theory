package io.github.metavacua.rule11.document;

import java.util.ArrayList;
import java.util.List;

/** The few ways in which the clauses of the rule's sentences are laid out: a label, then a value; a list of values; a full stop unless the text already has one. */
public final class Clauses {

  private Clauses() { }

  /** A label in the rule's words: {@code Warranted by:}. */
  public static Clause label(RuleWords words) { return Clause.of(RuleSpan.capitalised(words), Punctuation.COLON); }

  /** A value clause: a space, then the spans. */
  public static Clause value(List<? extends Span> spans) {
    List<Span> all = new ArrayList<>();
    all.add(Punctuation.SPACE);
    all.addAll(spans);
    return new Clause(all);
  }

  public static Clause value(Span first, Span... rest) {
    List<Span> l = new ArrayList<>();
    l.add(first);
    l.addAll(List.of(rest));
    return value(l);
  }

  /** The items separated by "; ", followed by a full stop. */
  public static List<Span> semicolonList(Iterable<? extends Span> items) {
    List<Span> out = new ArrayList<>();
    boolean first = true;
    for (Span s : items) {
      if (!first) out.add(Punctuation.SEMICOLON_SPACE);
      first = false;
      out.add(s);
    }
    out.add(Punctuation.STOP);
    return out;
  }

  /** A full stop, unless the text already ends a sentence: empty or one element. */
  public static List<Span> stopUnlessEnded(String text) { return text.matches("(?s).*[.!?]\\s*") ? List.of() : List.of(Punctuation.STOP); }

  /** What a sentence of the author's own words is made of: the span, and a full stop unless its text already ends a sentence. */
  public static List<Span> sentence(Span span) {
    List<Span> out = new ArrayList<>(List.of(span));
    out.addAll(stopUnlessEnded(span.text()));
    return out;
  }
}
