package io.github.metavacua.rule11.domain.paper;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.factual.Identification;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.shared.NonEmpty;

/** {@link Body}: identifiers and numbers are unique within the body, and a link refers to contentions that the body has. */
class BodyTest {

  private static LegalContention legal(String id, int number) {
    return Samples.legal(id, number, "A legal contention " + id + " (a placeholder).", new ExistingLaw(NonEmpty.of(Samples.authority("AU-" + id, "A statute for " + id))));
  }

  private static FactualContention fact(String id, int number) {
    return Samples.fact(id, number, "A factual contention " + id + " (a placeholder).", new Anticipated(NonEmpty.of(Identification.of(Samples.s("what " + id))), java.util.Optional.empty()));
  }

  private static Denial denial(String id) {
    return Samples.denial(id, "A denial " + id + " (a placeholder).", new BeliefOrLackOfInformation(Identification.of(Samples.s("belief " + id))));
  }

  private static Body body(List<LegalContention> legal, List<FactualContention> facts, Denials denials, List<SupportsLink> links) {
    return Samples.body(legal, facts, denials, links, new NotRequired());
  }

  @Test
  void aBodyWithDistinctIdsAndNumbersAndLinksToItsOwnContentionsIsBuilt() {
    Body b = assertDoesNotThrow(() -> body(List.of(legal("L1", 1), legal("L2", 2)), List.of(fact("F1", 1), fact("F2", 2)),
        new Denials.Some(NonEmpty.of(denial("D1"), denial("D2"))), List.of(Samples.link("L1", "F1"), Samples.link("L1", "F2"), Samples.link("L2", "F2"))));
    assertEquals(2, b.legal().size());
    assertEquals(2, b.facts().size());
    assertEquals(3, b.links().size());
  }

  @Test
  void numbersMayBeInAnyOrderAndNeedNotBeConsecutive() {
    assertDoesNotThrow(() -> body(List.of(legal("L1", 7), legal("L2", 2)), List.of(fact("F1", 40), fact("F2", 3)), new Denials.None(), List.of()));
  }

  @Test
  void twoLegalContentionsWithTheSameIdAreRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> body(List.of(legal("L1", 1), legal("L1", 2)), List.of(), new Denials.None(), List.of()));
    assertTrue(e.getMessage().contains("two legal contentions have the id L1"), e.getMessage());
  }

  @Test
  void twoLegalContentionsWithTheSameNumberAreRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> body(List.of(legal("L1", 3), legal("L2", 3)), List.of(), new Denials.None(), List.of()));
    assertTrue(e.getMessage().contains("two legal contentions are numbered 3"), e.getMessage());
  }

  @Test
  void twoFactualContentionsWithTheSameIdAreRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> body(List.of(), List.of(fact("F1", 1), fact("F1", 2)), new Denials.None(), List.of()));
    assertTrue(e.getMessage().contains("two factual contentions have the id F1"), e.getMessage());
  }

  @Test
  void twoFactualContentionsWithTheSameNumberAreRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> body(List.of(), List.of(fact("F1", 5), fact("F2", 5)), new Denials.None(), List.of()));
    assertTrue(e.getMessage().contains("two factual contentions are numbered 5"), e.getMessage());
  }

  @Test
  void twoDenialsWithTheSameIdAreRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> body(List.of(), List.of(), new Denials.Some(NonEmpty.of(denial("D1"), denial("D2"), denial("D1"))), List.of()));
    assertTrue(e.getMessage().contains("two denials have the id D1"), e.getMessage());
  }

  @Test
  void aLinkToALegalContentionThatThePaperDoesNotHaveIsRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.None(), List.of(Samples.link("L9", "F1"))));
    assertTrue(e.getMessage().contains("a link refers to the legal contention L9, which the paper does not have"), e.getMessage());
  }

  @Test
  void aLinkToAFactualContentionThatThePaperDoesNotHaveIsRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.None(), List.of(Samples.link("L1", "F9"))));
    assertTrue(e.getMessage().contains("a link refers to the factual contention F9, which the paper does not have"), e.getMessage());
  }

  @Test
  void aLinkWhenThePaperHasNoContentionsAtAllIsRefused() {
    assertThrows(IllegalArgumentException.class, () -> body(List.of(), List.of(), new Denials.None(), List.of(Samples.link("L1", "F1"))));
  }

  @Test
  void denialsThatAreNotListedAreNotCheckedForIds() {
    assertDoesNotThrow(() -> body(List.of(), List.of(), new Denials.None(), List.of()));
    assertDoesNotThrow(() -> body(List.of(), List.of(), new Denials.NoneStated(Samples.s("The paper denies nothing (a placeholder).")), List.of()));
  }

  @Test
  void theListsAreCopiedSoTheBodyDoesNotFollowTheOnesItWasGiven() {
    List<LegalContention> given = new ArrayList<>(List.of(legal("L1", 1)));
    Body b = body(given, List.of(), new Denials.None(), List.of());
    given.add(legal("L1", 1));
    assertEquals(1, b.legal().size());
    assertThrows(UnsupportedOperationException.class, () -> b.legal().add(legal("L2", 2)));
    assertThrows(UnsupportedOperationException.class, () -> b.facts().clear());
    assertThrows(UnsupportedOperationException.class, () -> b.links().clear());
  }

  @Test
  void aBodyWithTheSameComponentsIsEqual() {
    Body a = body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.None(), List.of(Samples.link("L1", "F1")));
    Body b = body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.None(), List.of(Samples.link("L1", "F1")));
    assertEquals(a, b);
    assertEquals(a.hashCode(), b.hashCode());
  }
}
