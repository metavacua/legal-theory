package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** (b)(1): "it is not being presented for any improper purpose". The signer's declared purpose. */
@Provision(B_1_PURPOSE)
public record PurposeSection(PurposeParagraph paragraph) implements Section {

  public PurposeSection {
    Objects.requireNonNull(paragraph, "paragraph");
  }

  @Override public String id() { return StructureId.B_1.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.labelled("(b)(1)", RuleWords.NOT_BEING_PRESENTED_FOR_ANY_IMPROPER_PURPOSE)); }
  @Override public List<Node> children() { return List.of(paragraph); }
}
