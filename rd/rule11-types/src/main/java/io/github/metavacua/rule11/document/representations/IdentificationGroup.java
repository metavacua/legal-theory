package io.github.metavacua.rule11.document.representations;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Sentence;

/**
 * The sentences of one identification: what is identified, why it is likely to have support, the further investigation or discovery. Each is present
 * only if the signer states it, and a group with none of them is not a group. What the contention's own text already says is not said again.
 */
public record IdentificationGroup(Optional<SpecificSentence> specific, Optional<LikelySentence> likely, Optional<PlanSentence> plan) {

  public IdentificationGroup {
    Objects.requireNonNull(specific, "specific");
    Objects.requireNonNull(likely, "likely");
    Objects.requireNonNull(plan, "plan");
    if (specific.isEmpty() && likely.isEmpty() && plan.isEmpty()) throw new IllegalArgumentException("an identification group has at least one sentence");
  }

  public List<Sentence> sentences() {
    List<Sentence> l = new ArrayList<>();
    specific.ifPresent(l::add);
    likely.ifPresent(l::add);
    plan.ifPresent(l::add);
    return List.copyOf(l);
  }
}
