package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;
import static io.github.metavacua.rule11.rule.ProvisionId.T_TITLE;

import java.util.Set;

import io.github.metavacua.rule11.rule.Provision;

/**
 * A certification regime: a rule under which a paper is presented and certified. Rule 11 is one implementation; the interface is open on
 * purpose, because regimes are non-exclusive. A paper's regime is a type parameter ({@code Paper<R extends Regime>}) whose value is kept, and
 * what a regime can do is stated as capability interfaces ({@link HasSafeHarbor}), so a method can demand exactly the capabilities it needs
 * with a bound such as {@code <R extends HasSafeHarbor & OtherCapability>}.
 */
@Provision({T_TITLE, D_S1})
public interface Regime {

  /** How the regime is cited, for example {@code Fed. R. Civ. P. 11}. */
  String citation();

  /** Whether any improper purpose counts ({@link ImproperPurposeScope#ANY}), or only a main one ({@link ImproperPurposeScope#PRIMARILY}). */
  ImproperPurposeScope improperPurposeScope();

  /** The categories of paper that the regime does not govern. A paper of such a category cannot be built under the regime. */
  Set<PaperCategory> excludedCategories();

  /** Whether the wording of the regime was read from a primary source. */
  SourceStatus sourceStatus();
}
