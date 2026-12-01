package io.github.metavacua.rule11.domain.paper;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.EnumSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.TestRegimes;
import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;

/**
 * Rule 11(d), "Inapplicability to Discovery": "This rule does not apply to disclosures and discovery requests, responses, objections, and motions under
 * Rules 26 through 37." The invariant that depends on the regime is held once, in {@code PaperContent}: a paper of a category that the regime excludes cannot be
 * built under it. It can be built under a regime that does not exclude it, so the rule is read from the regime and is not a list in the code.
 */
class ContentScopeTest {

  private static final EnumSet<PaperCategory> GOVERNED = EnumSet.of(PaperCategory.PLEADING, PaperCategory.WRITTEN_MOTION, PaperCategory.OTHER_PAPER);

  @TestFactory
  Stream<DynamicTest> aPaperOfADiscoveryCategoryCannotBeBuiltUnderRule11() {
    return PaperCategory.DISCOVERY.stream().map(category -> dynamicTest(category.name(), () -> {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new PaperContent<>(new Frcp11(), Samples.header("S1", category), Samples.emptyBody()));
      assertTrue(e.getMessage().contains("outside the scope of Fed. R. Civ. P. 11"), e.getMessage());
      assertTrue(e.getMessage().contains(category.name()), e.getMessage());
    }));
  }

  @TestFactory
  Stream<DynamicTest> aPaperOfADiscoveryCategoryCannotBeDraftedUnderRule11EitherWithoutBuildingItsContentFirst() {
    return PaperCategory.DISCOVERY.stream().map(category -> dynamicTest(category.name(), () ->
        assertThrows(IllegalArgumentException.class, () -> Samples.paperOf(new Frcp11(), category, Samples.emptyBody()))));
  }

  @TestFactory
  Stream<DynamicTest> aPleadingAWrittenMotionAndAnyOtherPaperAreInsideRule11() {
    return GOVERNED.stream().map(category -> dynamicTest(category.name(), () -> {
      PaperContent<Frcp11> content = assertDoesNotThrow(() -> new PaperContent<>(new Frcp11(), Samples.header("S1", category), Samples.emptyBody()));
      assertEquals(category, content.header().category());
      assertEquals(new Frcp11(), content.regime());
    }));
  }

  @TestFactory
  Stream<DynamicTest> aRegimeThatExcludesNothingAdmitsEveryCategory() {
    return EnumSet.allOf(PaperCategory.class).stream().map(category -> dynamicTest(category.name(), () ->
        assertDoesNotThrow(() -> new PaperContent<>(new TestRegimes.ExcludesNothing(), Samples.header("S1", category), Samples.emptyBody()))));
  }

  @TestFactory
  Stream<DynamicTest> aRegimeThatExcludesOnlyDisclosuresRefusesOnlyDisclosures() {
    return EnumSet.allOf(PaperCategory.class).stream().map(category -> dynamicTest(category.name(), () -> {
      if (category == PaperCategory.DISCLOSURE) {
        assertThrows(IllegalArgumentException.class, () -> new PaperContent<>(new TestRegimes.ExcludesDisclosuresOnly(), Samples.header("S1", category), Samples.emptyBody()));
      } else {
        assertDoesNotThrow(() -> new PaperContent<>(new TestRegimes.ExcludesDisclosuresOnly(), Samples.header("S1", category), Samples.emptyBody()));
      }
    }));
  }

  @TestFactory
  Stream<DynamicTest> californiaSection1287ExcludesTheSameCategories() {
    return PaperCategory.DISCOVERY.stream().map(category -> dynamicTest(category.name(), () -> {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Samples.paperOf(new Ccp1287(), category, Samples.emptyBody()));
      assertTrue(e.getMessage().contains("Cal. Code Civ. Proc. 128.7"), e.getMessage());
    }));
  }

  @Test
  void theRefusalNamesTheRegimeThatRefusesNotAFixedText() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> new PaperContent<>(new TestRegimes.ExcludesDisclosuresOnly(), Samples.header("S1", PaperCategory.DISCLOSURE), Samples.emptyBody()));
    assertTrue(e.getMessage().contains("A test regime that excludes disclosures"), e.getMessage());
  }

  @Test
  void contentKeepsTheRegimeTheHeaderAndTheBodyItWasGiven() {
    var header = Samples.header("S1", PaperCategory.WRITTEN_MOTION);
    var body = Samples.emptyBody();
    PaperContent<Frcp11> content = new PaperContent<>(new Frcp11(), header, body);
    assertEquals(header, content.header());
    assertEquals(body, content.body());
    assertEquals(content, new PaperContent<>(new Frcp11(), header, body));
  }
}
