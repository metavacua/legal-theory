package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_DENIALS;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** (b)(4): "the denials of factual contentions are warranted on the evidence or, if specifically so identified, are reasonably based on belief or a lack of information". */
@Provision(B_4_DENIALS)
public record DenialsSection(DenialsBody body) implements Section {

  public DenialsSection {
    Objects.requireNonNull(body, "body");
  }

  @Override public String id() { return StructureId.B_4.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.labelled("(b)(4)", RuleWords.DENIALS_OF_FACTUAL_CONTENTIONS)); }
  @Override public List<Node> children() { return body.children(); }
}
