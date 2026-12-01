package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_ANTICIPATED;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.rule.Provision;

/** The further investigation or discovery: {@code Further investigation or discovery: ...}, as the signer states it. */
@Provision(B_3_ANTICIPATED)
public record PlanSentence(Content plan) implements Sentence {

  public PlanSentence {
    Objects.requireNonNull(plan, "plan");
  }

  @Override public List<Clause> clauses() {
    List<Span> value = new ArrayList<>(List.of(plan));
    value.addAll(Clauses.stopUnlessEnded(plan.text()));
    return List.of(Clauses.label(RuleWords.FURTHER_INVESTIGATION_OR_DISCOVERY), Clauses.value(value));
  }
}
