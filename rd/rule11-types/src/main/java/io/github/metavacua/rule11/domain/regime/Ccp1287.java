package io.github.metavacua.rule11.domain.regime;

import java.time.Period;
import java.util.Set;

/**
 * California Code of Civil Procedure section 128.7. It is here to show that regimes are non-exclusive: a regime of its own that a paper can be bound by,
 * alone ({@code UnsignedPaper<Ccp1287>}) or together with Rule 11 ({@link Frcp11AndCcp1287}), and a capability ({@link HasSafeHarbor}) that can be demanded
 * without demanding Rule 11.
 *
 * <p>Its values are not read from the statute. The text of section 128.7 is not in this repository ({@code sources/} holds Rule 11 only), so no claim is made that
 * "primarily", twenty-one days or the five excluded categories are what the statute says: they are placeholders of the right shape, and the regime says as
 * much with {@link SourceStatus#SECONDARY_ONLY}. It carries no phrase of Rule 11, so it names none ({@code @Provision} is for what carries the rule's words), and it is
 * not a {@link Rule11}, so no document can be composed from it and the compiler says so.
 */
public record Ccp1287() implements Section1287, HasSafeHarbor {

  @Override public String citation() { return "Cal. Code Civ. Proc. 128.7"; }
  @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.PRIMARILY; }
  @Override public Set<PaperCategory> excludedCategories() { return PaperCategory.DISCOVERY; }
  @Override public SourceStatus sourceStatus() { return SourceStatus.SECONDARY_ONLY; }
  @Override public Period safeHarbor() { return Period.ofDays(21); }
}
