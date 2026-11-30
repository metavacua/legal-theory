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

  /** The last day of the period after service in which the challenged paper may be withdrawn or corrected. Only a regime with a safe harbor has one. */
  public <R extends HasSafeHarbor> LocalDate safeHarborEnds(R regime) { return served.plus(regime.safeHarbor()); }
}
