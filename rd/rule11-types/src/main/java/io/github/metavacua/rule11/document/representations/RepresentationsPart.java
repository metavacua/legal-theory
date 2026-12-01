package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_CAPTION;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Part;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/**
 * Subdivision (b), Representations to the Court: its lead-in, then its four paragraphs, (1) to (4), in the rule's order. The order and the presence of each are fixed
 * by the components.
 */
@Provision(B_CAPTION)
public record RepresentationsPart(LeadInSection leadIn, PurposeSection purpose, LegalContentionsSection legal, FactualContentionsSection factual, DenialsSection denials) implements Part {

  public RepresentationsPart {
    Objects.requireNonNull(leadIn, "leadIn");
    Objects.requireNonNull(purpose, "purpose");
    Objects.requireNonNull(legal, "legal");
    Objects.requireNonNull(factual, "factual");
    Objects.requireNonNull(denials, "denials");
  }

  @Override public String id() { return StructureId.B.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.labelled("(b)", RuleWords.REPRESENTATIONS_TO_THE_COURT)); }
  @Override public List<Node> children() { return List.of(leadIn, purpose, legal, factual, denials); }
}
