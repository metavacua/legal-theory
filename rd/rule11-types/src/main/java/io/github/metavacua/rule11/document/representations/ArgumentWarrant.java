package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_ARGUMENT;
import static io.github.metavacua.rule11.rule.ProvisionId.B_2_MODES;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;

/** Warranted by a nonfrivolous argument: the signer's statement of it, in one of four modes, and the existing law it builds on if the signer cites any. */
@Provision({B_2_ARGUMENT, B_2_MODES})
public record ArgumentWarrant(Mode mode, ArgumentSentence argument, Optional<AnchorsSentence> anchors) implements WarrantPart {

  public ArgumentWarrant {
    Objects.requireNonNull(mode, "mode");
    Objects.requireNonNull(argument, "argument");
    Objects.requireNonNull(anchors, "anchors");
  }

  @Override public List<Sentence> sentences() {
    List<Sentence> l = new ArrayList<>(List.of(argument));
    anchors.ifPresent(l::add);
    return List.copyOf(l);
  }
}
