package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;
import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_PERIOD;
import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;
import static io.github.metavacua.rule11.rule.ProvisionId.T_TITLE;

import java.time.Period;
import java.util.Set;

import io.github.metavacua.rule11.rule.Provision;

/** The Federal Rules of Civil Procedure, Rule 11. Its wording was read from the rule's own text. It is a {@link Rule11} and has a safe harbor ({@link HasSafeHarbor}). */
@Provision({T_TITLE, B_1_PURPOSE, C_2_S2_PERIOD, D_S1})
public record Frcp11() implements Rule11, HasSafeHarbor {

  /** "Rules 26 through 37": disclosures and discovery are outside Rule 11. */
  @Provision(D_S1)
  public static final RuleRange EXCLUDED_RULES = new RuleRange(26, 37);

  /** "within 21 days after service". */
  @Provision(C_2_S2_PERIOD)
  public static final Period SAFE_HARBOR = Period.ofDays(21);

  /** The five categories that the rule excludes. */
  @Provision(D_S1)
  public static final Set<PaperCategory> EXCLUDED_CATEGORIES = PaperCategory.DISCOVERY;

  @Override public String citation() { return "Fed. R. Civ. P. 11"; }
  @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
  @Override public Set<PaperCategory> excludedCategories() { return EXCLUDED_CATEGORIES; }
  @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
  @Override public Period safeHarbor() { return SAFE_HARBOR; }
}
