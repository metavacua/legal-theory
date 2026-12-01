package io.github.metavacua.rule11.document.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S3;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The paragraph of the affidavit. A paper that need not be verified has none. */
@Provision(A_S3)
public record VerificationParagraph(VerificationSentence verification) implements Paragraph {

  public VerificationParagraph {
    Objects.requireNonNull(verification, "verification");
  }

  @Override public String id() { return StructureId.A_VERIFICATION.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(verification); }
}
