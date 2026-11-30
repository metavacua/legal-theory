package io.github.metavacua.rule11.document.representations;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Sentence;

/** Warranted by existing law: one sentence, naming the authorities. */
public record ExistingLawWarrant(ExistingLawSentence existing) implements WarrantPart {

  public ExistingLawWarrant {
    Objects.requireNonNull(existing, "existing");
  }

  @Override public List<Sentence> sentences() { return List.of(existing); }
}
