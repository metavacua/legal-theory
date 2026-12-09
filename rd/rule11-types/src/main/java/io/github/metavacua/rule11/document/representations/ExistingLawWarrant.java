package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_EXISTING;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** Warranted by existing law: one sentence, naming the authorities. */
@Provision(B_2_EXISTING)
public record ExistingLawWarrant(ExistingLawSentence existing) implements WarrantPart {

  public ExistingLawWarrant {
    Objects.requireNonNull(existing, "existing");
  }

  @Override public List<Sentence> sentences() { return List.of(existing); }
}
