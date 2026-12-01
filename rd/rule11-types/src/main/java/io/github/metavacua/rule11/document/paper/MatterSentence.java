package io.github.metavacua.rule11.document.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.rule.NotInRule;

/** The matter in which the paper is presented, as the author names it. */
@NotInRule("The rule does not ask what matter the paper is in; the matter is the author's own paragraph, as the author wrote it, and a reader needs it to know "
    + "what the paper is about.")
public record MatterSentence(Content matter) implements Sentence {

  public MatterSentence {
    Objects.requireNonNull(matter, "matter");
  }

  @Override public List<Clause> clauses() {
    List<Span> spans = new ArrayList<>(List.of(matter));
    spans.addAll(Clauses.stopUnlessEnded(matter.text()));
    return List.of(new Clause(spans));
  }
}
