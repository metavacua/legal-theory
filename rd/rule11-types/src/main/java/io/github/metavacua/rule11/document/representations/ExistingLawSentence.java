package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_EXISTING;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleSpan;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Span;
import io.github.metavacua.rule11.rule.Provision;

/** "Warranted by existing law": {@code Warranted by: existing law (citation; citation).} */
@Provision(B_2_EXISTING)
public record ExistingLawSentence(List<Datum> authorities) implements Sentence {

  public ExistingLawSentence {
    Objects.requireNonNull(authorities, "authorities");
    authorities = List.copyOf(authorities);
    if (authorities.isEmpty()) throw new IllegalArgumentException("a warrant of existing law cites at least one authority");
  }

  @Override public List<Clause> clauses() {
    List<Span> value = new ArrayList<>(List.of(RuleSpan.inline(RuleWords.EXISTING_LAW), Punctuation.SPACE_OPEN));
    boolean first = true;
    for (Datum a : authorities) {
      if (!first) value.add(Punctuation.SEMICOLON_SPACE);
      first = false;
      value.add(a);
    }
    value.add(Punctuation.CLOSE_STOP);
    return List.of(Clauses.label(RuleWords.WARRANTED_BY), Clauses.value(value));
  }
}
