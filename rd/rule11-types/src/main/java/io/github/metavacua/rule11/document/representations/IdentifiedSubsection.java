package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_ANTICIPATED;
import static io.github.metavacua.rule11.rule.ProvisionId.B_3_IDENTIFIED;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Subsection;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.NonEmpty;

/** The factual contentions that are specifically so identified and will likely have evidentiary support: the second alternative of (b)(3). */
@Provision({B_3_IDENTIFIED, B_3_ANTICIPATED})
public record IdentifiedSubsection(NonEmpty<IdentifiedParagraph> paragraphs) implements Subsection {

  public IdentifiedSubsection {
    Objects.requireNonNull(paragraphs, "paragraphs");
  }

  @Override public String id() { return "b_3_identified"; }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(RuleWords.SPECIFICALLY_SO_IDENTIFIED)); }
  @Override public List<Node> children() { return List.copyOf(paragraphs.toList()); }
}
