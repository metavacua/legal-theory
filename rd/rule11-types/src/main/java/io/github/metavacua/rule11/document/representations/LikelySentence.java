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

/** Why the contention will likely have evidentiary support: {@code Will likely have evidentiary support: ...}, as the signer states it. */
@Provision(B_3_ANTICIPATED)
public record LikelySentence(Content why) implements Sentence {

  public LikelySentence {
    Objects.requireNonNull(why, "why");
  }

  @Override public List<Clause> clauses() {
    List<Span> value = new ArrayList<>(List.of(why));
    value.addAll(Clauses.stopUnlessEnded(why.text()));
    return List.of(Clauses.label(RuleWords.WILL_LIKELY_HAVE_EVIDENTIARY_SUPPORT), Clauses.value(value));
  }
}
