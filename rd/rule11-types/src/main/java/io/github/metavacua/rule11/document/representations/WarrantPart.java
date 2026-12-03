package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_ARGUMENT;
import static io.github.metavacua.rule11.rule.ProvisionId.B_2_EXISTING;

import java.util.List;

import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** A warrant, as the paper states it: warranted by existing law, or by a nonfrivolous argument. */
@Provision({B_2_EXISTING, B_2_ARGUMENT})
public sealed interface WarrantPart permits ExistingLawWarrant, ArgumentWarrant {

  /** The sentences in which the paper states the warrant. */
  List<Sentence> sentences();
}
