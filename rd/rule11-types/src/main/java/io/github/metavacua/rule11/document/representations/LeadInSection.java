package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_ACTS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_CERTIFIER;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_INQUIRY;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_STANDARD;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/**
 * The lead-in of subdivision (b), which comes before paragraph (1): the paragraph of the rule's own words ("By presenting to the court ... an attorney or unrepresented
 * party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:"), and, if the signer
 * gives one, the paragraph of the signer's account of the inquiry. The rule gives the lead-in no number and no caption, so the section has neither.
 */
@Provision({B_LEAD_PRESENTING, B_LEAD_ACTS, B_LEAD_CERTIFIER, B_LEAD_STANDARD, B_LEAD_INQUIRY})
public record LeadInSection(LeadInParagraph leadIn, Optional<InquiryAccountParagraph> inquiry) implements Section {

  public LeadInSection {
    Objects.requireNonNull(leadIn, "leadIn");
    Objects.requireNonNull(inquiry, "inquiry");
  }

  @Override public String id() { return StructureId.B_LEAD.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }

  @Override public List<Node> children() {
    List<Node> l = new ArrayList<>(List.of(leadIn));
    inquiry.ifPresent(l::add);
    return List.copyOf(l);
  }
}
