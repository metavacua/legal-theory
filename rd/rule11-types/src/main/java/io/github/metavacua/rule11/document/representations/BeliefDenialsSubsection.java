package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_BELIEF;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_IDENTIFIED;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Subsection;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The denials that are specifically so identified and reasonably based on belief or a lack of information: the second alternative of (b)(4). */
@Provision({B_4_IDENTIFIED, B_4_BELIEF})
public record BeliefDenialsSubsection(List<BeliefDenialParagraph> paragraphs) implements Subsection {

  public BeliefDenialsSubsection {
    Objects.requireNonNull(paragraphs, "paragraphs");
    paragraphs = List.copyOf(paragraphs);
    if (paragraphs.isEmpty()) throw new IllegalArgumentException("the subsection of denials based on belief or a lack of information has at least one paragraph");
  }

  @Override public String id() { return StructureId.B_4_IDENTIFIED.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(RuleWords.SPECIFICALLY_SO_IDENTIFIED)); }
  @Override public List<Node> children() { return List.copyOf(paragraphs); }
}
