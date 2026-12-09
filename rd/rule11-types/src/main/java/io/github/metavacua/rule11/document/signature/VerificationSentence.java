package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S3;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Clauses;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** The affidavit that verifies the paper or accompanies it: who declares, and what is declared. */
@Provision(A_S3)
public record VerificationSentence(Datum declarant, Content declaration) implements Sentence {

  public VerificationSentence {
    Objects.requireNonNull(declarant, "declarant");
    Objects.requireNonNull(declaration, "declaration");
  }

  @Override public List<Clause> clauses() {
    return List.of(Clauses.label(RuleWords.AFFIDAVIT), Clauses.value(declarant, Punctuation.COLON_SPACE, declaration));
  }
}
