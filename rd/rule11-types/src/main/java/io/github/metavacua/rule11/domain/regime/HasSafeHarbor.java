package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_PERIOD;

import java.time.Period;

import io.github.metavacua.rule11.rule.Provision;

/** A capability of a regime: a challenged paper may be withdrawn or corrected within a period after service of a motion for sanctions (Rule 11(c)(2): 21 days). */
@Provision(C_2_S2_PERIOD)
public interface HasSafeHarbor extends Regime {

  Period safeHarbor();
}
