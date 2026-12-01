package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_ARGUMENT;
import static io.github.metavacua.rule11.rule.ProvisionId.B_2_EXISTING;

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

/** "Warranted by a nonfrivolous argument": {@code Warranted by:} and the signer's statement of the argument, as written. */
@Provision({B_2_EXISTING, B_2_ARGUMENT})
public record ArgumentSentence(Content argument) implements Sentence {

  public ArgumentSentence {
    Objects.requireNonNull(argument, "argument");
  }

  @Override public List<Clause> clauses() {
    List<Span> value = new ArrayList<>(List.of(argument));
    value.addAll(Clauses.stopUnlessEnded(argument.text()));
    return List.of(Clauses.label(RuleWords.WARRANTED_BY), Clauses.value(value));
  }
}
