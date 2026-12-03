package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_1_EXAMPLES;
import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.StatementSentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The signer's purpose, as the signer states it. */
@Provision({B_1_PURPOSE, B_1_EXAMPLES})
public record PurposeParagraph(StatementSentence purpose) implements Paragraph {

  public PurposeParagraph {
    Objects.requireNonNull(purpose, "purpose");
  }

  @Override public String id() { return StructureId.B_1_1.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(purpose); }
}
