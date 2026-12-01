package io.github.metavacua.rule11.document.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_PAPER;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/**
 * What identifies the paper: its title, as the heading, and the paragraph that gives its category, the court, who presents it, when, and in what matter. The title is the
 * author's own; the rule asks for none, and it heads the paper because a reader must be told which paper it is.
 */
@Provision({A_S1_PAPER, B_LEAD_PRESENTING})
public record Identity(Content title, IdentityParagraph paragraph) implements Section {

  public Identity {
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(paragraph, "paragraph");
  }

  @Override public String id() { return StructureId.IDENTITY.value(); }
  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(title)); }
  @Override public List<Node> children() { return List.of(paragraph); }
}
