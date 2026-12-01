package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_INQUIRY;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The paragraph in which the signer gives an account of the inquiry that the certification was formed after ("formed after an inquiry reasonable under the circumstances"). It has no heading and no number. */
@Provision(B_LEAD_INQUIRY)
public record InquiryAccountParagraph(InquiryAccountSentence account) implements Paragraph {

  public InquiryAccountParagraph {
    Objects.requireNonNull(account, "account");
  }

  @Override public String id() { return StructureId.B_LEAD_2.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(account); }
}
