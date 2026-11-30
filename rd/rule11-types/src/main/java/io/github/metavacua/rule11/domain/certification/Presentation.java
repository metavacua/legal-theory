package io.github.metavacua.rule11.domain.certification;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_ACTS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;

import java.time.LocalDate;
import java.util.Objects;

import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Sha256;

/** One act of presenting a paper to a court, and the digest of the content that was presented. */
@Provision({B_LEAD_PRESENTING, B_LEAD_ACTS})
public record Presentation(PresentingAct act, Court court, LocalDate date, Sha256 contentDigest) {

  public Presentation {
    Objects.requireNonNull(act, "act");
    Objects.requireNonNull(court, "court");
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(contentDigest, "contentDigest");
  }
}
