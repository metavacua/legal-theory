package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_PERIOD;

import java.time.Period;

import io.github.metavacua.rule11.rule.Provision;

/**
 * A capability of a regime: a challenged paper may be withdrawn or corrected within a period after service of a motion for sanctions (Rule 11(c)(2): 21 days). A
 * regime that has none does not implement this interface, and the store records no period for it. The period is one alternative of the rule ("within 21 days after
 * service or within another time the court sets"): the time that a court sets is data of a motion ({@code SanctionsMotion}), not of a regime.
 */
@Provision(C_2_S2_PERIOD)
public interface HasSafeHarbor extends Regime {

  Period safeHarbor();
}
