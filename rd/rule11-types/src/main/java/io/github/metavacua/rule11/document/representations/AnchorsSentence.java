package io.github.metavacua.rule11.document.representations;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The existing law that an argument builds on: {@code Existing law: citation; citation.} */
public record AnchorsSentence(NonEmpty<Datum> authorities) implements Sentence {

  public AnchorsSentence {
    Objects.requireNonNull(authorities, "authorities");
  }

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clauses.label(RuleWords.EXISTING_LAW), Clauses.value(Clauses.semicolonList(authorities))); }
}
