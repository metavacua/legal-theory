package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;
import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_PERIOD;
import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;
import static io.github.metavacua.rule11.rule.ProvisionId.T_TITLE;

import java.time.Period;
import java.util.Set;

import io.github.metavacua.rule11.rule.Provision;

/**
 * California Code of Civil Procedure section 128.7. It is here to show that regimes are non-exclusive and that a capability can be demanded
 * without demanding Rule 11: it has a safe harbor, and its improper-purpose test is "primarily". Its wording was NOT read from a primary source in this
 * build, so it is not a {@link Rule11} and no document can be composed from it.
 */
@Provision({T_TITLE, B_1_PURPOSE, C_2_S2_PERIOD, D_S1})
public record Ccp1287() implements HasSafeHarbor {

  @Override public String citation() { return "Cal. Code Civ. Proc. 128.7"; }
  @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.PRIMARILY; }
  @Override public Set<PaperCategory> excludedCategories() { return PaperCategory.DISCOVERY; }
  @Override public SourceStatus sourceStatus() { return SourceStatus.SECONDARY_ONLY; }
  @Override public Period safeHarbor() { return Period.ofDays(21); }
}
