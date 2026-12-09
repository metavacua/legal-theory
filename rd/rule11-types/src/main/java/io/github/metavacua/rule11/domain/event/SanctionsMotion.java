package io.github.metavacua.rule11.domain.event;

import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S1;
import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_PERIOD;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The content that a motion for sanctions must carry: "made separately from any other motion", describing "the specific conduct that allegedly
 * violates Rule 11(b)", and served. Only a signed paper, one that has been presented, can be challenged, and only under a regime with a safe harbor.
 * Making the motion, and deciding it, are not modelled: they are acts of a movant and of a court.
 *
 * @param challenged the signed paper that the motion challenges
 * @param unit what of it the motion challenges, "the challenged paper, claim, defense, contention, or denial": the paper itself, or a part of it that it has
 * @param courtSetEnd the last day of "another time the court sets", if the court has set one: data from the court's order, which the model never makes
 */
@Provision({C_2_S1, C_2_S2_PERIOD})
public record SanctionsMotion<R extends HasSafeHarbor>(SignedPaper<R> challenged, ChallengedUnit unit, Statement specificConduct, Service service,
                                                       Optional<LocalDate> courtSetEnd) {

  public SanctionsMotion {
    Objects.requireNonNull(challenged, "challenged");
    Objects.requireNonNull(unit, "unit");
    Objects.requireNonNull(specificConduct, "specificConduct");
    Objects.requireNonNull(service, "service");
    Objects.requireNonNull(courtSetEnd, "courtSetEnd");
    if (!isPartOf(unit, challenged)) throw new IllegalArgumentException("the motion challenges " + unit + ", which the paper " + challenged.id() + " does not have");
  }

  /** A motion that challenges the paper as a whole and has no other time than the period that the regime has. */
  public SanctionsMotion(SignedPaper<R> challenged, Statement specificConduct, Service service) {
    this(challenged, new ChallengedUnit.OfPaper(Objects.requireNonNull(challenged, "challenged").id()), specificConduct, service, Optional.empty());
  }

  /** Whether the paper is the unit, or has it: the paper itself, or a legal contention, a factual contention or a denial that the paper holds. */
  private static boolean isPartOf(ChallengedUnit unit, Paper<?> paper) {
    return switch (unit) {
      case ChallengedUnit.OfPaper p -> p.id().equals(paper.id());
      case ChallengedUnit.OfLegalContention c -> paper.body().legal().stream().anyMatch(l -> l.id().equals(c.id()));
      case ChallengedUnit.OfFactualContention f -> paper.body().facts().stream().anyMatch(x -> x.id().equals(f.id()));
      case ChallengedUnit.OfDenial d -> paper.body().denials() instanceof Denials.Some some && some.denials().stream().anyMatch(x -> x.id().equals(d.id()));
    };
  }

  /**
   * The last day of the period of Rule 11(c)(2), "within 21 days after service or within another time the court sets", as the data gives it: the last day of the
   * other time that the court has set, if it has set one, and otherwise the day of service plus the regime's period. The second is date arithmetic of the rule's
   * first alternative and nothing more: a day that is a weekend or a holiday is not skipped (Rule 6(a) is not computed). It says nothing of what follows from the
   * date, such as whether the motion may be filed or the challenged unit was withdrawn or corrected in time: that is for a court.
   */
  public LocalDate periodEnd() { return courtSetEnd.orElseGet(() -> service.periodEnd(challenged.regime())); }
}
