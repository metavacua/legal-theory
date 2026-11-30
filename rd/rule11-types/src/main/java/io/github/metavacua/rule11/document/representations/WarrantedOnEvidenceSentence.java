package io.github.metavacua.rule11.document.representations;

import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.shared.NonEmpty;

/** "Are warranted on the evidence": {@code Warranted on the evidence: item; item.} */
public record WarrantedOnEvidenceSentence(NonEmpty<Datum> evidence) implements Sentence {

  public WarrantedOnEvidenceSentence {
    Objects.requireNonNull(evidence, "evidence");
  }

  @Override public NonEmpty<Clause> clauses() { return NonEmpty.of(Clauses.label(RuleWords.WARRANTED_ON_THE_EVIDENCE), Clauses.value(Clauses.semicolonList(evidence))); }
}
