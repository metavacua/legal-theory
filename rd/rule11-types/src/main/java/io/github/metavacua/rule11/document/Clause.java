package io.github.metavacua.rule11.document;

import java.util.Objects;

import io.github.metavacua.rule11.shared.NonEmpty;

/** A clause: a run of spans, as the rule's own sentences are made of clauses ("the claims ... are warranted by existing law", "or by a nonfrivolous argument ..."). */
public record Clause(NonEmpty<Span> spans) {

  public Clause {
    Objects.requireNonNull(spans, "spans");
  }

  public static Clause of(Span first, Span... rest) { return new Clause(NonEmpty.of(first, rest)); }

  public String text() {
    StringBuilder sb = new StringBuilder();
    for (Span s : spans) sb.append(s.text());
    return sb.toString();
  }
}
