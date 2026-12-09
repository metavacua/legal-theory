package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** "Have evidentiary support": {@code Evidentiary support: item; item.} */
@Provision(B_3_SUPPORT)
public record SupportSentence(List<Datum> evidence) implements Sentence {

  public SupportSentence {
    Objects.requireNonNull(evidence, "evidence");
    evidence = List.copyOf(evidence);
    if (evidence.isEmpty()) throw new IllegalArgumentException("evidentiary support cites at least one item of evidence");
  }

  @Override public List<Clause> clauses() { return List.of(Clauses.label(RuleWords.EVIDENTIARY_SUPPORT), Clauses.value(Clauses.semicolonList(evidence))); }
}
