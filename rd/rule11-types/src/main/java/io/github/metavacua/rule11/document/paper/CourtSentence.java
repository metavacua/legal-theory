package io.github.metavacua.rule11.document.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.rule.Provision;

/** The court to which the paper is presented: {@code The court: ...} ("By presenting to the court a pleading, written motion, or other paper"). */
@Provision(B_LEAD_PRESENTING)
public record CourtSentence(Datum court) implements Sentence {

  public CourtSentence {
    Objects.requireNonNull(court, "court");
  }

  @Override public List<Clause> clauses() {
    List<Span> value = new ArrayList<>(List.of(court));
    value.addAll(Clauses.stopUnlessEnded(court.text()));
    return List.of(Clauses.label(RuleWords.THE_COURT), Clauses.value(value));
  }
}
