package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;
import static io.github.metavacua.rule11.rule.ProvisionId.T_TITLE;

import java.util.Set;

import io.github.metavacua.rule11.rule.Provision;

/**
 * A certification regime: a rule under which a paper is presented and certified. The interface is open on purpose, because regimes are non-exclusive: several
 * of them may bind one paper. A paper's regime is a type parameter ({@code Paper<R extends Regime>}) whose value is kept, and each regime, and each thing that a
 * regime can do, is an interface of its own that a regime's type implements: the rules ({@link Rule11}, {@link Section1287}) and the capabilities
 * ({@link HasSafeHarbor}). A method demands exactly what it needs with a bound, {@code <R extends Rule11 & Section1287>} or {@code <R extends HasSafeHarbor>}, and a
 * regime that several rules bind is one type that implements them all ({@link Frcp11AndCcp1287}), whose methods settle where the rules differ.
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
