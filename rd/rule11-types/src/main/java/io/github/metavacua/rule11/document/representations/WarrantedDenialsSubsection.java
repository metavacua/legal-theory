package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_WARRANTED;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Subsection;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The denials that are warranted on the evidence: the first alternative of (b)(4). */
@Provision(B_4_WARRANTED)
public record WarrantedDenialsSubsection(List<WarrantedDenialParagraph> paragraphs) implements Subsection {

  public WarrantedDenialsSubsection {
    Objects.requireNonNull(paragraphs, "paragraphs");
    paragraphs = List.copyOf(paragraphs);
    if (paragraphs.isEmpty()) throw new IllegalArgumentException("the subsection of denials warranted on the evidence has at least one paragraph");
  }

  @Override public String id() { return StructureId.B_4_WARRANTED.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(RuleWords.WARRANTED_ON_THE_EVIDENCE)); }
  @Override public List<Node> children() { return List.copyOf(paragraphs); }
}
