package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_CONTENTIONS;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** (b)(2): "the claims, defenses, and other legal contentions are warranted by existing law or by a nonfrivolous argument ...". One paragraph for each legal contention; a paper may have none. */
@Provision(B_2_CONTENTIONS)
public record LegalContentionsSection(List<LegalContentionParagraph> paragraphs) implements Section {

  public LegalContentionsSection {
    Objects.requireNonNull(paragraphs, "paragraphs");
    paragraphs = List.copyOf(paragraphs);
  }

  @Override public String id() { return StructureId.B_2.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.labelled("(b)(2)", RuleWords.LEGAL_CONTENTIONS)); }
  @Override public List<Node> children() { return List.copyOf(paragraphs); }
}
