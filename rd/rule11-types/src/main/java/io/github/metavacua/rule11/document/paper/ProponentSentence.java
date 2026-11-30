package io.github.metavacua.rule11.document.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;

/** Who presents the paper, as the author states it. */
public record ProponentSentence(Content proponent) implements Sentence {

  public ProponentSentence {
    Objects.requireNonNull(proponent, "proponent");
  }

  @Override public List<Clause> clauses() {
    List<Span> spans = new ArrayList<>(List.of(proponent));
    spans.addAll(Clauses.stopUnlessEnded(proponent.text()));
    return List.of(new Clause(spans));
  }
}
