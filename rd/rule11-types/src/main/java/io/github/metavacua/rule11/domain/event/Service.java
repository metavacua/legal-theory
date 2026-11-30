package io.github.metavacua.rule11.domain.event;

import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_SERVICE;

import java.time.LocalDate;
import java.util.Objects;

import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/** Service of a motion for sanctions "under Rule 5": an event, recorded as data. */
@Provision(C_2_S2_SERVICE)
public record Service(LocalDate served, String method) {

  public Service {
    Objects.requireNonNull(served, "served");
    Checks.nonBlank(method, "method of service");
  }

  /**
   * The day that is the regime's period after the day of service: the last day of the period of the rule's first alternative, "within 21 days after service", by
   * plain date arithmetic. A day that is a weekend or a holiday is not skipped (Rule 6(a) is not computed), and nothing is said of what follows from the date.
   * Only a regime with a safe harbor has a period.
   */
  public LocalDate periodEnd(HasSafeHarbor regime) { return served.plus(Objects.requireNonNull(regime, "regime").safeHarbor()); }
}
