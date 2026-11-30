package io.github.metavacua.rule11.document;

import java.util.List;
import java.util.Objects;

/** A clause: a run of spans, as the rule's own sentences are made of clauses ("the claims ... are warranted by existing law", "or by a nonfrivolous argument ..."). It has at least one span. */
public record Clause(List<Span> spans) {

  public Clause {
    Objects.requireNonNull(spans, "spans");
    spans = List.copyOf(spans);
    if (spans.isEmpty()) throw new IllegalArgumentException("a clause has at least one span");
  }

  public static Clause of(Span... spans) { return new Clause(List.of(spans)); }

  public String text() {
    StringBuilder sb = new StringBuilder();
    for (Span s : spans) sb.append(s.text());
    return sb.toString();
  }
}
