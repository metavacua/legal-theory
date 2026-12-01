package io.github.metavacua.rule11.domain.regime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Period;
import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.app.Main;
import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * Several regimes may bind one paper. A regime is a type that implements the interface of each rule that binds the paper and of each capability that it has; a
 * method demands exactly what it needs with a bound; and a regime that two rules bind says, where they differ, which of them wins. The compile-time case 15 shows
 * what the compiler refuses; this class shows what it accepts, and what the combined regime says.
 */
class CombinedRegimeTest {

  /** A method that demands that Rule 11 and California section 128.7 both bind the paper: an intersection bound over the project's own regime types. */
  private static <R extends Rule11 & Section1287> String boundByBoth(UnsignedPaper<R> paper) {
    return paper.regime().citation() + " [" + paper.id() + "]";
  }

  /** A method that demands that Rule 11 binds the paper and that its regime has a safe harbor: two interfaces that are not rules of one family. */
  private static <R extends Rule11 & HasSafeHarbor> Period harborOfARule11Paper(Paper<R> paper) {
    return paper.regime().safeHarbor();
  }

  private static final Frcp11AndCcp1287 BOTH = new Frcp11AndCcp1287();

  @Test
  void aMethodThatDemandsBothRulesAcceptsAPaperUnderTheCombinedRegime() {
    UnsignedPaper<Frcp11AndCcp1287> paper = Samples.paperOf(BOTH, PaperCategory.PLEADING, Samples.emptyBody());
    assertEquals("Fed. R. Civ. P. 11 and Cal. Code Civ. Proc. 128.7 [S1]", boundByBoth(paper));
  }

  @Test
  void aMethodThatDemandsARuleAndACapabilityAcceptsARegimeThatHasBothAndTheCombinedRegimeIsOne() {
    assertEquals(Period.ofDays(21), harborOfARule11Paper(Samples.pleading(Samples.emptyBody())));
    assertEquals(Period.ofDays(21), harborOfARule11Paper(Samples.paperOf(BOTH, PaperCategory.PLEADING, Samples.emptyBody())));
  }

  @Test
  void theCombinedRegimeIsEveryInterfaceThatItsRulesAndItsCapabilityAre() {
    assertInstanceOf(Rule11.class, BOTH);
    assertInstanceOf(Section1287.class, BOTH);
    assertInstanceOf(HasSafeHarbor.class, BOTH);
    assertInstanceOf(Regime.class, BOTH);
  }

  @Test
  void eachRuleAloneIsOnlyItsOwnAndNeitherIsTheOther() {
    assertFalse(Section1287.class.isInstance(new Frcp11()), "Rule 11 is not section 128.7");
    assertFalse(Rule11.class.isInstance(new Ccp1287()), "section 128.7 is not Rule 11: no document is composed from it");
    assertInstanceOf(Section1287.class, new Ccp1287());
    assertInstanceOf(Rule11.class, new Frcp11());
    assertNotEquals(BOTH, new Frcp11());
    assertNotEquals(BOTH, new Ccp1287());
    assertEquals(new Frcp11AndCcp1287(), BOTH);
    assertEquals(new Frcp11AndCcp1287().hashCode(), BOTH.hashCode());
  }

  @Test
  void theCapabilitiesAreInterfacesOfTheirOwnAndNoRuleImpliesOne() {
    assertFalse(HasSafeHarbor.class.isAssignableFrom(Rule11.class), "that the wording is loaded does not imply a safe harbor");
    assertFalse(HasSafeHarbor.class.isAssignableFrom(Section1287.class), "that section 128.7 binds a paper does not imply one either");
    assertFalse(HasSafeHarbor.class.isInstance(new TestRegimeWithoutHarbor()), "a Rule 11 regime may lack the capability");
  }

  private record TestRegimeWithoutHarbor() implements Rule11 {
    @Override public String citation() { return "a Rule 11 regime without a safe harbor"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { return Set.of(); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
  }

  // ------------------------------------------------------------------------------------------------ where the two rules differ, the combination settles it

  @Test
  void theImproperPurposeTestIsTheStricterOne() {
    assertEquals(ImproperPurposeScope.ANY, new Frcp11().improperPurposeScope());
    assertEquals(ImproperPurposeScope.PRIMARILY, new Ccp1287().improperPurposeScope());
    assertEquals(ImproperPurposeScope.ANY, BOTH.improperPurposeScope(), "any improper purpose counts, as Rule 11 says, though section 128.7 counts a primary one");
  }

  @Test
  void theExcludedCategoriesAreTheUnionOfThoseThatEitherRuleExcludes() {
    assertTrue(BOTH.excludedCategories().containsAll(new Frcp11().excludedCategories()));
    assertTrue(BOTH.excludedCategories().containsAll(new Ccp1287().excludedCategories()));
    assertEquals(EnumSet.of(PaperCategory.DISCLOSURE, PaperCategory.DISCOVERY_REQUEST, PaperCategory.DISCOVERY_RESPONSE, PaperCategory.DISCOVERY_OBJECTION,
        PaperCategory.DISCOVERY_MOTION), BOTH.excludedCategories());
    assertThrows(UnsupportedOperationException.class, () -> BOTH.excludedCategories().clear());
    for (PaperCategory governed : EnumSet.of(PaperCategory.PLEADING, PaperCategory.WRITTEN_MOTION, PaperCategory.OTHER_PAPER)) {
      assertFalse(BOTH.excludedCategories().contains(governed), governed + " is governed by both");
    }
  }

  @Test
  void theWordingIsAsWellReadAsTheLessWellReadOfTheTwoSoTheCombinationInheritsTheCaveat() {
    assertEquals(SourceStatus.PRIMARY_TEXT, new Frcp11().sourceStatus());
    assertEquals(SourceStatus.SECONDARY_ONLY, new Ccp1287().sourceStatus());
    assertEquals(SourceStatus.SECONDARY_ONLY, BOTH.sourceStatus());
  }

  @Test
  void theSafeHarborIsTheLongerOfTheTwoPeriodsAndNoShorterThanEither() {
    assertEquals(Period.ofDays(21), BOTH.safeHarbor());
    assertEquals(Period.ofDays(21), new Frcp11().safeHarbor());
    assertEquals(Period.ofDays(21), new Ccp1287().safeHarbor());
  }

  // ------------------------------------------------------------------------------------------------ what a paper under it can do

  @Test
  void aPaperUnderTheCombinedRegimeIsOutsideBothRulesIfItIsOfACategoryEitherExcludes() {
    for (PaperCategory category : PaperCategory.DISCOVERY) {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Samples.paperOf(BOTH, category, Samples.emptyBody()));
      assertTrue(e.getMessage().contains("outside the scope of Fed. R. Civ. P. 11 and Cal. Code Civ. Proc. 128.7"), e.getMessage());
    }
  }

  @Test
  void aPaperUnderTheCombinedRegimeHasTheDocumentOfRule11AndCanBeSigned() {
    Rule11Composer composer = new Rule11Composer();
    UnsignedPaper<Frcp11AndCcp1287> paper = UnsignedPaper.draft(BOTH, Fixtures.everyKind().header(), Fixtures.everyKind().body());
    assertEquals(composer.compose(Fixtures.everyKind()), composer.compose(paper), "the document is of Rule 11's words, whichever other rule binds the paper too");
    SignedPaper<Frcp11AndCcp1287> signed = paper.sign(new Signature(Fixtures.signers(), java.time.LocalDate.of(2000, 1, 3), Sha256.of("signed")));
    assertEquals(BOTH, signed.regime());
    assertTrue(Main.documentOf(composer, signed).isPresent());
  }
}
