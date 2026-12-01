package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_ACTS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_CERTIFIER;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_INQUIRY;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_STANDARD;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The paragraph of the lead-in of (b): the one sentence that says who certifies, to what standard and after what inquiry. It has no heading and no number. */
@Provision({B_LEAD_PRESENTING, B_LEAD_ACTS, B_LEAD_CERTIFIER, B_LEAD_STANDARD, B_LEAD_INQUIRY})
public record LeadInParagraph(LeadInSentence leadIn) implements Paragraph {

  public LeadInParagraph {
    Objects.requireNonNull(leadIn, "leadIn");
  }

  @Override public String id() { return StructureId.B_LEAD_1.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(leadIn); }
}
