package io.github.metavacua.rule11.document.paper;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.NotInRule;

/** Who presents the paper, as the author states it. */
@NotInRule("Subdivision (a) asks who signs a paper and the lead-in of (b) who certifies it, and neither asks that the paper say who presents it and in what "
    + "capacity; the proponent is the author's own statement of it.")
public record ProponentSentence(Content proponent) implements Sentence {

  public ProponentSentence {
    Objects.requireNonNull(proponent, "proponent");
  }

  @Override public List<Clause> clauses() {
    return List.of(new Clause(Clauses.sentence(proponent)));
  }
}
