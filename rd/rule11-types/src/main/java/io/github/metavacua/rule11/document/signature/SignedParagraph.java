package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The paragraph that says the paper is signed. */
@Provision(A_S1_SIGNED)
public record SignedParagraph(SignedSentence signed) implements Paragraph {

  public SignedParagraph {
    Objects.requireNonNull(signed, "signed");
  }

  @Override public String id() { return StructureId.A_SIGNED.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(signed); }
}
