package io.github.metavacua.rule11.domain.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.TestRegimes;
import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Frcp11AndCcp1287;
import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The period of Rule 11(c)(2): the motion "must not be filed or be presented to the court if the challenged paper, claim, defense, contention, or denial is
 * withdrawn or appropriately corrected within 21 days after service or within another time the court sets." The model records the service, the unit that
 * the motion challenges, the length of the period that the regime has, and the last day of another time if the court has set one (data from its order); and it
 * does plain date arithmetic with them. It does not decide whether the motion may be filed, because that is a constraint on a party's act, and it does not
 * count weekends and holidays out (Rule 6).
 */
class SafeHarborTest {

  private static final Statement CONDUCT = Statement.of("The conduct that allegedly violates Rule 11(b) (a placeholder).");

  private static <R extends HasSafeHarbor> SignedPaper<R> signed(R regime) {
    UnsignedPaper<R> paper = UnsignedPaper.draft(regime, Samples.header("S1", PaperCategory.PLEADING), Samples.emptyBody());
    return paper.sign(new Signature(Fixtures.signers(), LocalDate.of(2000, 1, 3), Sha256.of("signed")));
  }

  private static Service servedOn(int year, int month, int day) { return new Service(LocalDate.of(year, month, day), "by mail under Rule 5 (a placeholder)"); }

  @TestFactory
  Stream<DynamicTest> twentyOneDaysAfterServiceForRule11ForCaliforniaAndForBoth() {
    record Case(LocalDate served, LocalDate ends, String why) { }
    return Stream.of(
        new Case(LocalDate.of(2000, 1, 10), LocalDate.of(2000, 1, 31), "within a month"),
        new Case(LocalDate.of(2000, 1, 31), LocalDate.of(2000, 2, 21), "from the end of a month"),
        new Case(LocalDate.of(2000, 2, 15), LocalDate.of(2000, 3, 7), "across the leap day of 2000"),
        new Case(LocalDate.of(2001, 2, 15), LocalDate.of(2001, 3, 8), "across the end of February in a year with no leap day"),
        new Case(LocalDate.of(2000, 12, 20), LocalDate.of(2001, 1, 10), "across the end of a year"),
        new Case(LocalDate.of(2000, 12, 31), LocalDate.of(2001, 1, 21), "from the last day of a year"))
        .map(c -> dynamicTest(c.why(), () -> {
          Service service = new Service(c.served(), "by mail (a placeholder)");
          assertEquals(c.ends(), service.periodEnd(new Frcp11()), "Rule 11");
          assertEquals(c.ends(), service.periodEnd(new Ccp1287()), "section 128.7");
          assertEquals(c.ends(), service.periodEnd(new Frcp11AndCcp1287()), "both");
          assertEquals(c.ends(), new SanctionsMotion<>(signed(new Frcp11()), CONDUCT, service).periodEnd(), "the motion, Rule 11");
          assertEquals(c.ends(), new SanctionsMotion<>(signed(new Ccp1287()), CONDUCT, service).periodEnd(), "the motion, section 128.7");
          assertEquals(c.ends(), new SanctionsMotion<>(signed(new Frcp11AndCcp1287()), CONDUCT, service).periodEnd(), "the motion, both");
        }));
  }

  @Test
  void theLengthOfThePeriodIsTheRegimesAndNotTheNumberTwentyOne() {
    // a regime with another period gives another end: the length belongs to the regime that the paper is under
    HasSafeHarbor fortnight = new TestRegimes.FortnightHarbor();
    assertEquals(LocalDate.of(2000, 1, 24), servedOn(2000, 1, 10).periodEnd(fortnight));
    assertEquals(LocalDate.of(2000, 1, 24), new SanctionsMotion<>(signed(new TestRegimes.FortnightHarbor()), CONDUCT, servedOn(2000, 1, 10)).periodEnd());
    assertEquals(LocalDate.of(2000, 1, 31), servedOn(2000, 1, 10).periodEnd(new Frcp11()));
  }

  @Test
  void theDayOfServiceIsNotCountedAndThePeriodEndsTwentyOneDaysLater() {
    LocalDate served = LocalDate.of(2000, 3, 1);
    assertEquals(served.plusDays(21), servedOn(2000, 3, 1).periodEnd(new Frcp11()));
    assertTrue(servedOn(2000, 3, 1).periodEnd(new Frcp11()).isAfter(served));
  }

  @Test
  void aDayThatIsAWeekendIsNotSkippedBecauseRule6IsNotComputed() {
    // 1 January 2000 was a Saturday, and so was the twenty-first day after it: the model says so, and a court counts the days (Rule 6(a)(1)(C))
    Service service = servedOn(2000, 1, 1);
    assertEquals(DayOfWeek.SATURDAY, service.served().getDayOfWeek());
    assertEquals(LocalDate.of(2000, 1, 22), service.periodEnd(new Frcp11()));
    assertEquals(DayOfWeek.SATURDAY, service.periodEnd(new Frcp11()).getDayOfWeek());
  }

  // ------------------------------------------------------------------------------------------------ "or within another time the court sets"

  @Test
  void theLastDayOfAnotherTimeThatTheCourtSetsIsTheEndOfThePeriodWhenThereIsOne() {
    SignedPaper<Frcp11> paper = signed(new Frcp11());
    Service service = servedOn(2000, 1, 10);
    SanctionsMotion<Frcp11> byTheRule = new SanctionsMotion<>(paper, new ChallengedUnit.OfPaper(paper.id()), CONDUCT, service, Optional.empty());
    SanctionsMotion<Frcp11> longer = new SanctionsMotion<>(paper, new ChallengedUnit.OfPaper(paper.id()), CONDUCT, service, Optional.of(LocalDate.of(2000, 3, 1)));
    SanctionsMotion<Frcp11> shorter = new SanctionsMotion<>(paper, new ChallengedUnit.OfPaper(paper.id()), CONDUCT, service, Optional.of(LocalDate.of(2000, 1, 12)));

    assertEquals(LocalDate.of(2000, 1, 31), byTheRule.periodEnd(), "no other time: the first alternative of the rule");
    assertEquals(LocalDate.of(2000, 3, 1), longer.periodEnd(), "the court set a later day: the date is the court's, and not the service date plus 21 days");
    assertEquals(LocalDate.of(2000, 1, 12), shorter.periodEnd(), "the court set an earlier day: the date is the court's as well");
    assertEquals(Optional.of(LocalDate.of(2000, 3, 1)), longer.courtSetEnd());
    assertNotEquals(byTheRule, longer, "the time that the court sets is part of what the motion is");
  }

  @Test
  void aTimeThatTheCourtSetsDoesNotDependOnTheRegimeItselfHavingAnotherPeriod() {
    // "another time the court sets" is data of a motion, and a regime with another period (a fortnight) is another regime: they are not the same thing
    SignedPaper<TestRegimes.FortnightHarbor> paper = signed(new TestRegimes.FortnightHarbor());
    SanctionsMotion<TestRegimes.FortnightHarbor> set = new SanctionsMotion<>(paper, new ChallengedUnit.OfPaper(paper.id()), CONDUCT, servedOn(2000, 1, 10),
        Optional.of(LocalDate.of(2000, 2, 1)));
    assertEquals(LocalDate.of(2000, 2, 1), set.periodEnd());
    assertEquals(LocalDate.of(2000, 1, 24), new SanctionsMotion<>(paper, CONDUCT, servedOn(2000, 1, 10)).periodEnd());
  }

  // ------------------------------------------------------------------------------------------------ the unit that the motion challenges

  @Test
  void aMotionNamesTheUnitThatItChallengesWhichIsThePaperOrAPartOfIt() {
    ExistingLaw law = new ExistingLaw(List.of(Samples.authority("AU1", "A statute (a placeholder)")));
    var legal = Samples.legal("L1", 1, "A legal contention (a placeholder).", law);
    var fact = Samples.fact("F1", 1, "A fact (a placeholder).", Samples.evidenced(Samples.evidence("EV1", "an item (a placeholder)")));
    var denial = Samples.denial("D1", "A denial (a placeholder).", new BeliefOrLackOfInformation(Samples.s("belief")));
    var body = Samples.body(List.of(legal), List.of(fact), new Denials.Some(List.of(denial)), List.of(), new NotRequired());
    SignedPaper<Frcp11> paper = Samples.pleading(body).sign(new Signature(Fixtures.signers(), LocalDate.of(2000, 1, 3), Sha256.of("signed")));
    Service service = servedOn(2000, 1, 10);

    for (ChallengedUnit unit : List.of(new ChallengedUnit.OfPaper(new PaperId("S1")), new ChallengedUnit.OfLegalContention(new ContentionId("L1")),
        new ChallengedUnit.OfFactualContention(new FactId("F1")), new ChallengedUnit.OfDenial(new DenialId("D1")))) {
      SanctionsMotion<Frcp11> motion = new SanctionsMotion<>(paper, unit, CONDUCT, service, Optional.empty());
      assertEquals(unit, motion.unit());
      assertEquals(paper, motion.challenged());
    }
    assertEquals(new ChallengedUnit.OfPaper(new PaperId("S1")), new SanctionsMotion<>(paper, CONDUCT, service).unit(), "the motion without a unit challenges the paper");
  }

  @TestFactory
  Stream<DynamicTest> aMotionCannotChallengeWhatThePaperDoesNotHave() {
    SignedPaper<Frcp11> paper = signed(new Frcp11());
    return Stream.<ChallengedUnit>of(new ChallengedUnit.OfPaper(new PaperId("OTHER")), new ChallengedUnit.OfLegalContention(new ContentionId("L9")),
        new ChallengedUnit.OfFactualContention(new FactId("F9")), new ChallengedUnit.OfDenial(new DenialId("D9")))
        .map(unit -> dynamicTest(unit.toString(), () -> {
          IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new SanctionsMotion<>(paper, unit, CONDUCT, servedOn(2000, 1, 10), Optional.empty()));
          assertTrue(e.getMessage().contains("which the paper S1 does not have"), e.getMessage());
        }));
  }

  // ------------------------------------------------------------------------------------------------ the records

  @Test
  void aServiceRecordsTheDateAndTheMethodAndRefusesABlankMethodOrNoDate() {
    Service service = servedOn(2000, 1, 10);
    assertEquals(LocalDate.of(2000, 1, 10), service.served());
    assertEquals("by mail under Rule 5 (a placeholder)", service.method());
    assertThrows(IllegalArgumentException.class, () -> new Service(LocalDate.of(2000, 1, 10), ""));
    assertThrows(IllegalArgumentException.class, () -> new Service(LocalDate.of(2000, 1, 10), "  "));
    assertThrows(NullPointerException.class, () -> new Service(null, "by mail"));
    assertThrows(NullPointerException.class, () -> new Service(LocalDate.of(2000, 1, 10), null));
    assertThrows(NullPointerException.class, () -> service.periodEnd(null));
  }

  @Test
  void aMotionNeedsASignedPaperTheUnitTheSpecificConductTheServiceAndSaysWhetherTheCourtSetAnotherTime() {
    SignedPaper<Frcp11> paper = signed(new Frcp11());
    Service service = servedOn(2000, 1, 10);
    ChallengedUnit unit = new ChallengedUnit.OfPaper(paper.id());
    SanctionsMotion<Frcp11> motion = new SanctionsMotion<>(paper, unit, CONDUCT, service, Optional.empty());
    assertEquals(paper, motion.challenged());
    assertEquals(unit, motion.unit());
    assertEquals(CONDUCT, motion.specificConduct());
    assertEquals(service, motion.service());
    assertEquals(Optional.empty(), motion.courtSetEnd());
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(null, unit, CONDUCT, service, Optional.empty()));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(paper, null, CONDUCT, service, Optional.empty()));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(paper, unit, null, service, Optional.empty()));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(paper, unit, CONDUCT, null, Optional.empty()));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(paper, unit, CONDUCT, service, null));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(null, CONDUCT, service));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(paper, null, service));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(paper, CONDUCT, null));
  }

  @Test
  void aMotionUnderCaliforniaNeedsOnlyTheSafeHarborCapabilityNotRule11() {
    SanctionsMotion<Ccp1287> motion = new SanctionsMotion<>(signed(new Ccp1287()), CONDUCT, servedOn(2000, 1, 10));
    assertEquals(LocalDate.of(2000, 1, 31), motion.periodEnd());
    assertEquals(new Ccp1287(), motion.challenged().regime());
  }

  @Test
  void aMotionIsEqualToAnotherWithTheSameComponents() {
    SanctionsMotion<Frcp11> a = new SanctionsMotion<>(signed(new Frcp11()), CONDUCT, servedOn(2000, 1, 10));
    SanctionsMotion<Frcp11> b = new SanctionsMotion<>(signed(new Frcp11()), CONDUCT, servedOn(2000, 1, 10));
    assertEquals(a, b);
    assertEquals(a.hashCode(), b.hashCode());
  }

  @Test
  void theOrderThatDescribesAndExplainsASanctionIsData() {
    SanctionOrder order = new SanctionOrder(Statement.of("The conduct (a placeholder)."), Statement.of("The basis (a placeholder)."));
    assertEquals("The conduct (a placeholder).", order.sanctionedConduct().text());
    assertEquals("The basis (a placeholder).", order.basis().text());
    assertThrows(NullPointerException.class, () -> new SanctionOrder(null, Statement.of("x")));
    assertThrows(NullPointerException.class, () -> new SanctionOrder(Statement.of("x"), null));
  }
}
