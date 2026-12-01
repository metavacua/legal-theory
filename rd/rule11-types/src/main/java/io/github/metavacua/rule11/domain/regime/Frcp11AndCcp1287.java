package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;
import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_PERIOD;
import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;
import static io.github.metavacua.rule11.rule.ProvisionId.T_TITLE;

import java.time.LocalDate;
import java.time.Period;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import io.github.metavacua.rule11.rule.Provision;

/**
 * A paper that both Federal Rule of Civil Procedure 11 and California Code of Civil Procedure section 128.7 bind. It is a {@link Rule11}, a {@link Section1287}
 * and a {@link HasSafeHarbor}, so a method that demands {@code R extends Rule11 & Section1287} accepts a paper under it and does not accept a paper under
 * {@link Frcp11} or {@link Ccp1287} alone. Where the two rules say different things, the methods below settle it, each in the way that the paper's signer has
 * least room in:
 *
 * <ul>
 * <li>the improper-purpose test is the stricter one: Rule 11 counts <em>any</em> improper purpose and section 128.7 only a <em>primary</em> one, and a paper bound
 *     by both is tested by the first ({@link ImproperPurposeScope#ANY});</li>
 * <li>the categories of paper that are outside the regime are the union of those that either rule excludes: a paper that one of the rules does not govern is not a
 *     paper that both bind;</li>
 * <li>the wording is as well read as the less well read of the two: it is {@link SourceStatus#SECONDARY_ONLY} if either is;</li>
 * <li>the safe harbor is the longer of the two periods: a motion for sanctions may be filed only when no rule bars it, and the combination bars it for as long as
 *     either rule does.</li>
 * </ul>
 *
 * <p>The values of section 128.7 are not read from the statute (its text is not in this repository), and no claim is made that they are right
 * (see {@link Ccp1287}): the combination inherits that caveat, and says so in its source status. Its Rule 11 part is read from the rule's own text.
 */
@Provision({T_TITLE, B_1_PURPOSE, C_2_S2_PERIOD, D_S1})
public record Frcp11AndCcp1287() implements Rule11, Section1287, HasSafeHarbor {

  private static final Frcp11 RULE = new Frcp11();
  private static final Ccp1287 SECTION = new Ccp1287();

  /** The categories that either rule excludes. */
  private static final Set<PaperCategory> EXCLUDED = union(RULE.excludedCategories(), SECTION.excludedCategories());

  /** Periods are not comparable ({@link Period} has no order), so they are compared by the day that each leads to from one date. */
  private static final Comparator<Period> BY_LENGTH = Comparator.comparingLong(period -> LocalDate.EPOCH.plus(period).toEpochDay());

  private static Set<PaperCategory> union(Set<PaperCategory> first, Set<PaperCategory> second) {
    Set<PaperCategory> both = EnumSet.noneOf(PaperCategory.class);
    both.addAll(first);
    both.addAll(second);
    return Collections.unmodifiableSet(both);
  }

  @Override public String citation() { return RULE.citation() + " and " + SECTION.citation(); }

  @Override public ImproperPurposeScope improperPurposeScope() {
    return RULE.improperPurposeScope() == ImproperPurposeScope.ANY || SECTION.improperPurposeScope() == ImproperPurposeScope.ANY
        ? ImproperPurposeScope.ANY : ImproperPurposeScope.PRIMARILY;
  }

  @Override public Set<PaperCategory> excludedCategories() { return EXCLUDED; }

  @Override public SourceStatus sourceStatus() {
    return RULE.sourceStatus() == SourceStatus.PRIMARY_TEXT && SECTION.sourceStatus() == SourceStatus.PRIMARY_TEXT ? SourceStatus.PRIMARY_TEXT : SourceStatus.SECONDARY_ONLY;
  }

  @Override public Period safeHarbor() { return Collections.max(List.of(RULE.safeHarbor(), SECTION.safeHarbor()), BY_LENGTH); }
}
