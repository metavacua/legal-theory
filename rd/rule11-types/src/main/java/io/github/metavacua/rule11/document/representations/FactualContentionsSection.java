package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_CONTENTIONS;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/**
 * (b)(3): "the factual contentions have evidentiary support or, if specifically so identified, will likely have evidentiary support after ... further
 * investigation or discovery". The two alternatives of the rule are two subsections, in that order; a paper may have either, both or neither.
 */
@Provision(B_3_CONTENTIONS)
public record FactualContentionsSection(Optional<SupportedSubsection> supported, Optional<IdentifiedSubsection> identified) implements Section {

  public FactualContentionsSection {
    Objects.requireNonNull(supported, "supported");
    Objects.requireNonNull(identified, "identified");
  }

  @Override public String id() { return StructureId.B_3.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.labelled("(b)(3)", RuleWords.FACTUAL_CONTENTIONS)); }
  @Override public List<Node> children() {
    List<Node> l = new ArrayList<>();
    supported.ifPresent(l::add);
    identified.ifPresent(l::add);
    return List.copyOf(l);
  }
}
