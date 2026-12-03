package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_EXISTING;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** The existing law that an argument builds on: {@code Existing law: citation; citation.} */
@Provision(B_2_EXISTING)
public record AnchorsSentence(List<Datum> authorities) implements Sentence {

  public AnchorsSentence {
    Objects.requireNonNull(authorities, "authorities");
    authorities = List.copyOf(authorities);
    if (authorities.isEmpty()) throw new IllegalArgumentException("the existing law that an argument builds on names at least one authority");
  }

  @Override public List<Clause> clauses() { return List.of(Clauses.label(RuleWords.EXISTING_LAW), Clauses.value(Clauses.semicolonList(authorities))); }
}
