package io.github.metavacua.rule11.domain.regime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.time.Period;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.domain.TestRegimes;

/** The regimes: Rule 11 and California section 128.7, the capabilities that a regime may have, the categories a regime excludes, and the catalogue of regimes. */
class RegimesTest {

  @Test
  void rule11IsReadFromTheRulesOwnText() {
    Frcp11 rule = new Frcp11();
    assertEquals("Fed. R. Civ. P. 11", rule.citation());
    assertEquals(ImproperPurposeScope.ANY, rule.improperPurposeScope());
    assertEquals(SourceStatus.PRIMARY_TEXT, rule.sourceStatus());
    assertEquals(Period.ofDays(21), rule.safeHarbor());
    assertEquals(PaperCategory.DISCOVERY, rule.excludedCategories());
  }

  @Test
  void rule11ExcludesDisclosuresAndDiscoveryAndNothingElse() {
    assertEquals(EnumSet.of(PaperCategory.DISCLOSURE, PaperCategory.DISCOVERY_REQUEST, PaperCategory.DISCOVERY_RESPONSE,
        PaperCategory.DISCOVERY_OBJECTION, PaperCategory.DISCOVERY_MOTION), new Frcp11().excludedCategories());
    for (PaperCategory governed : EnumSet.of(PaperCategory.PLEADING, PaperCategory.WRITTEN_MOTION, PaperCategory.OTHER_PAPER)) {
      assertFalse(new Frcp11().excludedCategories().contains(governed), governed + " is governed by Rule 11(a)");
    }
  }

  @Test
  void theConstantsThatNameTheRulesNumbersAreTheRulesNumbers() {
    assertEquals(new RuleRange(26, 37), Frcp11.EXCLUDED_RULES, "Rules 26 through 37");
    assertEquals(Period.ofDays(21), Frcp11.SAFE_HARBOR, "within 21 days after service");
    assertEquals(PaperCategory.DISCOVERY, Frcp11.EXCLUDED_CATEGORIES);
  }

  @Test
  void californiaSection1287IsARegimeWithASafeHarborAndNoLoadedWording() {
    Ccp1287 california = new Ccp1287();
    assertInstanceOf(Section1287.class, california);
    assertEquals("Cal. Code Civ. Proc. 128.7", california.citation());
    assertEquals(ImproperPurposeScope.PRIMARILY, california.improperPurposeScope());
    assertEquals(SourceStatus.SECONDARY_ONLY, california.sourceStatus());
    assertEquals(Period.ofDays(21), california.safeHarbor());
    assertEquals(PaperCategory.DISCOVERY, california.excludedCategories());
    assertInstanceOf(HasSafeHarbor.class, california);
    assertFalse(Rule11.class.isInstance(california), "no document can be composed from a regime whose wording was not read");
  }

  @Test
  void rule11IsARule11RegimeWithASafeHarborAndARegimeAndBeingARule11RegimeDoesNotImplyTheSafeHarbor() {
    Frcp11 rule = new Frcp11();
    assertInstanceOf(Rule11.class, rule);
    assertInstanceOf(HasSafeHarbor.class, rule);
    assertInstanceOf(Regime.class, rule);
    assertFalse(HasSafeHarbor.class.isAssignableFrom(Rule11.class), "the wording is loaded, and a safe harbor is another capability");
    assertTrue(Regime.class.isAssignableFrom(Rule11.class));
    assertTrue(Regime.class.isAssignableFrom(Section1287.class));
    assertTrue(Regime.class.isAssignableFrom(HasSafeHarbor.class));
  }

  @Test
  void regimesWithoutComponentsAreEqualToEachOtherAndToNoOtherRegime() {
    assertEquals(new Frcp11(), new Frcp11());
    assertEquals(new Frcp11().hashCode(), new Frcp11().hashCode());
    assertNotEquals(new Frcp11(), new Ccp1287());
    assertNotEquals(new Frcp11(), new Frcp11AndCcp1287());
    assertNotEquals(new Ccp1287(), new Frcp11AndCcp1287());
  }

  @Test
  void theSetsOfExcludedCategoriesCannotBeChanged() {
    assertThrows(UnsupportedOperationException.class, () -> PaperCategory.DISCOVERY.add(PaperCategory.PLEADING));
    assertThrows(UnsupportedOperationException.class, () -> PaperCategory.DISCOVERY.remove(PaperCategory.DISCLOSURE));
    assertThrows(UnsupportedOperationException.class, () -> new Frcp11().excludedCategories().clear());
    assertThrows(UnsupportedOperationException.class, () -> new Ccp1287().excludedCategories().clear());
    assertEquals(5, PaperCategory.DISCOVERY.size());
  }

  @Test
  void aRegimeThatIsNotMadeHereCanHaveTheCapabilityOrLackIt() {
    assertInstanceOf(HasSafeHarbor.class, new TestRegimes.FortnightHarbor());
    assertEquals(Period.ofDays(14), new TestRegimes.FortnightHarbor().safeHarbor());
    assertFalse(HasSafeHarbor.class.isInstance(new TestRegimes.Plain()));
    assertInstanceOf(Rule11.class, new TestRegimes.ExcludesNothing());
    assertEquals(Set.of(), new TestRegimes.ExcludesNothing().excludedCategories());
  }

  // ------------------------------------------------------------------------------------------------ RuleRange

  @Test
  void aRangeOfRulesRunsFromARuleToALaterOrTheSameRule() {
    assertEquals(26, new RuleRange(26, 37).from());
    assertEquals(37, new RuleRange(26, 37).to());
    assertEquals(new RuleRange(5, 5), new RuleRange(5, 5));
    assertEquals(new RuleRange(1, 2), new RuleRange(1, 2));
    assertNotEquals(new RuleRange(1, 2), new RuleRange(1, 3));
  }

  @TestFactory
  Stream<DynamicTest> aRangeThatDoesNotStartAtARuleOrEndsBeforeItStartsIsRefused() {
    return Stream.of(new int[] {0, 5}, new int[] {-1, 5}, new int[] {5, 4}, new int[] {37, 26}, new int[] {0, 0}, new int[] {Integer.MIN_VALUE, Integer.MAX_VALUE})
        .map(r -> dynamicTest(r[0] + ".." + r[1], () -> {
          IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new RuleRange(r[0], r[1]));
          assertTrue(e.getMessage().contains(r[0] + ".." + r[1]), e.getMessage());
        }));
  }

  // ------------------------------------------------------------------------------------------------ the catalogue

  @Test
  void theStandardCatalogueKnowsTheThreeRegimesByTheIdsUnderWhichTheyAreStored() {
    RegimeCatalogue catalogue = RegimeCatalogue.standard();
    assertEquals(Optional.of(new Frcp11()), catalogue.find("FRCP 11"));
    assertEquals(Optional.of(new Ccp1287()), catalogue.find("CCP 128.7"));
    assertEquals(Optional.of(new Frcp11AndCcp1287()), catalogue.find("FRCP 11 + CCP 128.7"));
    assertEquals("FRCP 11", catalogue.idOf(new Frcp11()));
    assertEquals("CCP 128.7", catalogue.idOf(new Ccp1287()));
    assertEquals("FRCP 11 + CCP 128.7", catalogue.idOf(new Frcp11AndCcp1287()));
  }

  @Test
  void anIdThatTheCatalogueDoesNotKnowIsEmptyAndTheIdsAreExact() {
    RegimeCatalogue catalogue = RegimeCatalogue.standard();
    for (String unknown : new String[] {"", "frcp 11", "FRCP11", "FRCP 11 ", "CCP 128", "Fed. R. Civ. P. 11"}) {
      assertEquals(Optional.empty(), catalogue.find(unknown), "'" + unknown + "'");
    }
    assertThrows(NullPointerException.class, () -> catalogue.find(null));
  }

  @Test
  void aRegimeThatTheCatalogueDoesNotKnowHasNoId() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> RegimeCatalogue.standard().idOf(new TestRegimes.Plain()));
    assertTrue(e.getMessage().contains("does not know"), e.getMessage());
  }

  @TestFactory
  Stream<DynamicTest> findAndIdOfAreInverseForEveryRegimeThatTheCatalogueKnows() {
    RegimeCatalogue catalogue = RegimeCatalogue.standard();
    return Stream.of(new Frcp11(), new Ccp1287(), new Frcp11AndCcp1287()).map(r -> dynamicTest(r.citation(), () -> assertEquals(Optional.of(r), catalogue.find(catalogue.idOf(r)))));
  }

  @Test
  void aCatalogueCanBeMadeOfAnyRegimesSoAStoreCanNameThem() {
    RegimeCatalogue catalogue = RegimeCatalogue.of(Map.of("PLAIN", new TestRegimes.Plain(), "FORTNIGHT", new TestRegimes.FortnightHarbor()));
    assertEquals(Optional.of(new TestRegimes.Plain()), catalogue.find("PLAIN"));
    assertEquals("FORTNIGHT", catalogue.idOf(new TestRegimes.FortnightHarbor()));
    assertEquals(Optional.empty(), catalogue.find("FRCP 11"), "only the regimes it was made of");
    assertThrows(IllegalArgumentException.class, () -> catalogue.idOf(new Frcp11()));
  }

  @Test
  void twoIdsForOneRegimeAreRefusedBecauseTheIdOfTheRegimeWouldBeAmbiguous() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> RegimeCatalogue.of(Map.of("A", new Frcp11(), "B", new Frcp11())));
    assertTrue(e.getMessage().contains("two ids name one regime"), e.getMessage());
  }

  @Test
  void aCatalogueRefusesNullsAndDoesNotFollowTheMapItWasMadeFrom() {
    assertThrows(NullPointerException.class, () -> RegimeCatalogue.of(null));
    Map<String, Regime> withNull = new HashMap<>();
    withNull.put("NONE", null);
    assertThrows(NullPointerException.class, () -> RegimeCatalogue.of(withNull));

    Map<String, Regime> given = new HashMap<>(Map.of("FRCP 11", new Frcp11()));
    RegimeCatalogue catalogue = RegimeCatalogue.of(given);
    given.put("CCP 128.7", new Ccp1287());
    assertEquals(Optional.empty(), catalogue.find("CCP 128.7"));
    assertThrows(NullPointerException.class, () -> catalogue.idOf(null));
  }

  @Test
  void twoStandardCataloguesAgree() {
    assertEquals(RegimeCatalogue.standard().idOf(new Frcp11()), RegimeCatalogue.standard().idOf(new Frcp11()));
    assertEquals(RegimeCatalogue.standard().find("CCP 128.7"), RegimeCatalogue.standard().find("CCP 128.7"));
  }
}
