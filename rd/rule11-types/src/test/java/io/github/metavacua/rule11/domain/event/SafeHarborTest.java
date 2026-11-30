package io.github.metavacua.rule11.domain.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.TestRegimes;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The safe harbor of Rule 11(c)(2): the motion "must not be filed or be presented to the court if the challenged paper, claim, defense, contention, or
 * denial is withdrawn or appropriately corrected within 21 days after service or within another time the court sets." The model records the service and
 * the length of the period that the regime has; it does not decide whether the motion may be filed, because that is a constraint on a party's act.
 */
class SafeHarborTest {

  private static final Statement CONDUCT = Statement.of("The conduct that allegedly violates Rule 11(b) (a placeholder).");

  private static <R extends HasSafeHarbor> SignedPaper<R> signed(R regime) {
    UnsignedPaper<R> paper = UnsignedPaper.draft(regime, Samples.header("S1", PaperCategory.PLEADING), Samples.emptyBody());
    return paper.sign(new Signature(Fixtures.signers(), LocalDate.of(2000, 1, 3), Sha256.of("signed")));
  }

  private static Service servedOn(int year, int month, int day) { return new Service(LocalDate.of(year, month, day), "by mail under Rule 5 (a placeholder)"); }

  @TestFactory
  Stream<DynamicTest> twentyOneDaysAfterServiceForRule11AndForCalifornia() {
    record Case(LocalDate served, LocalDate ends, String why) { }
    return Stream.of(
        new Case(LocalDate.of(2000, 1, 10), LocalDate.of(2000, 1, 31), "within a month"),
        new Case(LocalDate.of(2000, 1, 31), LocalDate.of(2000, 2, 21), "from the end of a month"),
        new Case(LocalDate.of(2000, 2, 15), LocalDate.of(2000, 3, 7), "across the leap day of 2000"),
        new Case(LocalDate.of(2001, 2, 15), LocalDate.of(2001, 3, 8), "across the end of February in a year with no leap day"),
        new Case(LocalDate.of(2000, 12, 20), LocalDate.of(2001, 1, 10), "across the end of a year"),
        new Case(LocalDate.of(2000, 12, 31), LocalDate.of(2001, 1, 21), "from the last day of a year"))
        .map(c -> dynamicTest(c.why(), () -> {
          assertEquals(c.ends(), new Service(c.served(), "by mail (a placeholder)").safeHarborEnds(new Frcp11()), "Rule 11");
          assertEquals(c.ends(), new Service(c.served(), "by mail (a placeholder)").safeHarborEnds(new Ccp1287()), "section 128.7");
          assertEquals(c.ends(), new SanctionsMotion<>(signed(new Frcp11()), CONDUCT, new Service(c.served(), "by mail (a placeholder)")).safeHarborEnds(), "the motion, Rule 11");
          assertEquals(c.ends(), new SanctionsMotion<>(signed(new Ccp1287()), CONDUCT, new Service(c.served(), "by mail (a placeholder)")).safeHarborEnds(), "the motion, section 128.7");
        }));
  }

  @Test
  void theLengthOfThePeriodIsTheRegimesAndNotTheNumberTwentyOne() {
    // "Or within another time the court sets": a regime with another period gives another end.
    HasSafeHarbor fortnight = new TestRegimes.FortnightHarbor();
    assertEquals(LocalDate.of(2000, 1, 24), servedOn(2000, 1, 10).safeHarborEnds(fortnight));
    assertEquals(LocalDate.of(2000, 1, 24), new SanctionsMotion<>(signed(new TestRegimes.FortnightHarbor()), CONDUCT, servedOn(2000, 1, 10)).safeHarborEnds());
    assertEquals(LocalDate.of(2000, 1, 31), servedOn(2000, 1, 10).safeHarborEnds(new Frcp11()));
  }

  @Test
  void theDayOfServiceIsNotCountedAndThePeriodEndsTwentyOneDaysLater() {
    LocalDate served = LocalDate.of(2000, 3, 1);
    assertEquals(served.plusDays(21), servedOn(2000, 3, 1).safeHarborEnds(new Frcp11()));
    assertTrue(servedOn(2000, 3, 1).safeHarborEnds(new Frcp11()).isAfter(served));
  }

  @Test
  void aServiceRecordsTheDateAndTheMethodAndRefusesABlankMethodOrNoDate() {
    Service service = servedOn(2000, 1, 10);
    assertEquals(LocalDate.of(2000, 1, 10), service.served());
    assertEquals("by mail under Rule 5 (a placeholder)", service.method());
    assertThrows(IllegalArgumentException.class, () -> new Service(LocalDate.of(2000, 1, 10), ""));
    assertThrows(IllegalArgumentException.class, () -> new Service(LocalDate.of(2000, 1, 10), "  "));
    assertThrows(NullPointerException.class, () -> new Service(null, "by mail"));
    assertThrows(NullPointerException.class, () -> new Service(LocalDate.of(2000, 1, 10), null));
  }

  @Test
  void aMotionNeedsASignedPaperTheSpecificConductAndTheService() {
    SignedPaper<Frcp11> paper = signed(new Frcp11());
    Service service = servedOn(2000, 1, 10);
    SanctionsMotion<Frcp11> motion = new SanctionsMotion<>(paper, CONDUCT, service);
    assertEquals(paper, motion.challenged());
    assertEquals(CONDUCT, motion.specificConduct());
    assertEquals(service, motion.service());
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(null, CONDUCT, service));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(paper, null, service));
    assertThrows(NullPointerException.class, () -> new SanctionsMotion<>(paper, CONDUCT, null));
  }

  @Test
  void aMotionUnderCaliforniaNeedsOnlyTheSafeHarborCapabilityNotRule11() {
    SanctionsMotion<Ccp1287> motion = new SanctionsMotion<>(signed(new Ccp1287()), CONDUCT, servedOn(2000, 1, 10));
    assertEquals(LocalDate.of(2000, 1, 31), motion.safeHarborEnds());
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
