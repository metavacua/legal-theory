package io.github.metavacua.rule11.document.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The matter in which the paper is presented, as the author names it. */
public record MatterSentence(Content matter) implements Sentence {

  public MatterSentence {
    Objects.requireNonNull(matter, "matter");
  }

  @Override public NonEmpty<Clause> clauses() {
    List<Span> spans = new ArrayList<>(List.of(matter));
    spans.addAll(Clauses.stopUnlessEnded(matter.text()));
    return NonEmpty.of(new Clause(NonEmpty.from(spans).orElseThrow()));
  }
}
