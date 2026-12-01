package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_WARRANTED;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** "Are warranted on the evidence": {@code Warranted on the evidence: item; item.} */
@Provision(B_4_WARRANTED)
public record WarrantedOnEvidenceSentence(List<Datum> evidence) implements Sentence {

  public WarrantedOnEvidenceSentence {
    Objects.requireNonNull(evidence, "evidence");
    evidence = List.copyOf(evidence);
    if (evidence.isEmpty()) throw new IllegalArgumentException("a sentence that warrants denials on the evidence cites at least one item of evidence");
  }

  @Override public List<Clause> clauses() { return List.of(Clauses.label(RuleWords.WARRANTED_ON_THE_EVIDENCE), Clauses.value(Clauses.semicolonList(evidence))); }
}
