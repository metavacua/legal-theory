package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Subsection;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The factual contentions that have evidentiary support: the first alternative of (b)(3). */
@Provision(B_3_SUPPORT)
public record SupportedSubsection(List<SupportedParagraph> paragraphs) implements Subsection {

  public SupportedSubsection {
    Objects.requireNonNull(paragraphs, "paragraphs");
    paragraphs = List.copyOf(paragraphs);
    if (paragraphs.isEmpty()) throw new IllegalArgumentException("the subsection of contentions with evidentiary support has at least one paragraph");
  }

  @Override public String id() { return StructureId.B_3_SUPPORTED.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(RuleWords.EVIDENTIARY_SUPPORT)); }
  @Override public List<Node> children() { return List.copyOf(paragraphs); }
}
