package io.github.metavacua.rule11.document;

import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;
import static io.github.metavacua.rule11.rule.ProvisionId.B_2_CONTENTIONS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_3_CONTENTIONS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_DENIALS;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;

/** A sentence that is entirely the author's: a contention, a purpose, a denial, a statement that there are no denials. It is exactly what the author wrote. */
@Provision({B_1_PURPOSE, B_2_CONTENTIONS, B_3_CONTENTIONS, B_4_DENIALS})
public record StatementSentence(Content statement) implements Sentence {

  public StatementSentence {
    Objects.requireNonNull(statement, "statement");
  }

  @Override public List<Clause> clauses() { return List.of(Clause.of(statement)); }
}
