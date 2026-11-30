package io.github.metavacua.rule11.domain.event;

import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S1;

import java.time.LocalDate;
import java.util.Objects;

import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The content that a motion for sanctions must carry: "made separately from any other motion", describing "the specific conduct that allegedly
 * violates Rule 11(b)", and served. Only a signed paper, one that has been presented, can be challenged, and only under a regime with a safe harbor.
 * Making the motion, and deciding it, are not modelled: they are acts of a movant and of a court.
 */
@Provision(C_2_S1)
public record SanctionsMotion<R extends HasSafeHarbor>(SignedPaper<R> challenged, Statement specificConduct, Service service) {

  public SanctionsMotion {
    Objects.requireNonNull(challenged, "challenged");
    Objects.requireNonNull(specificConduct, "specificConduct");
    Objects.requireNonNull(service, "service");
  }

  /** The last day on which the challenged paper may be withdrawn or corrected without the motion being filed. */
  public LocalDate safeHarborEnds() { return service.safeHarborEnds(challenged.regime()); }
}
