package io.github.metavacua.rule11.document.representations;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;

/** The existing law that an argument builds on: {@code Existing law: citation; citation.} */
public record AnchorsSentence(List<Datum> authorities) implements Sentence {

  public AnchorsSentence {
    Objects.requireNonNull(authorities, "authorities");
    authorities = List.copyOf(authorities);
    if (authorities.isEmpty()) throw new IllegalArgumentException("the existing law that an argument builds on names at least one authority");
  }

  @Override public List<Clause> clauses() { return List.of(Clauses.label(RuleWords.EXISTING_LAW), Clauses.value(Clauses.semicolonList(authorities))); }
}
