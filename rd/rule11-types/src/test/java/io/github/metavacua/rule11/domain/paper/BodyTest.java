package io.github.metavacua.rule11.domain.paper;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.domain.factual.Anticipated;

/** {@link Body}: identifiers and numbers are unique within the body, and a link refers to contentions that the body has. */
class BodyTest {

  private static LegalContention legal(String id, int number) {
    return Samples.legal(id, number, "A legal contention " + id + " (a placeholder).", new ExistingLaw(List.of(Samples.authority("AU-" + id, "A statute for " + id))));
  }

  private static FactualContention fact(String id, int number) {
    return Samples.fact(id, number, "A factual contention " + id + " (a placeholder).", new Anticipated(Optional.of(Samples.s("what " + id)), Optional.empty(), Optional.empty(), java.util.Optional.empty()));
  }

  private static FactualContention fact(String id, int number, String... topics) {
    return new FactualContention(new FactId(id), number, Samples.s("A factual contention " + id + " (a placeholder)."),
        new Anticipated(Optional.of(Samples.s("what " + id)), Optional.empty(), Optional.empty(), java.util.Optional.empty()), Set.of(topics));
  }

  private static Denial denial(String id) {
    return Samples.denial(id, "A denial " + id + " (a placeholder).", new BeliefOrLackOfInformation(Samples.s("belief " + id)));
  }

  private static Body body(List<LegalContention> legal, List<FactualContention> facts, Denials denials, List<SupportsLink> links) {
    return Samples.body(legal, facts, denials, links, new NotRequired());
  }

  @Test
  void aBodyWithDistinctIdsAndNumbersAndLinksToItsOwnContentionsIsBuilt() {
    Body b = assertDoesNotThrow(() -> body(List.of(legal("L1", 1), legal("L2", 2)), List.of(fact("F1", 1), fact("F2", 2)),
        new Denials.Some(List.of(denial("D1"), denial("D2"))), List.of(Samples.link("L1", "F1"), Samples.link("L1", "F2"), Samples.link("L2", "F2"))));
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
        () -> body(List.of(), List.of(), new Denials.Some(List.of(denial("D1"), denial("D2"), denial("D1"))), List.of()));
    assertTrue(e.getMessage().contains("two denials have the id D1"), e.getMessage());
  }

  @Test
  void anIdNamesOneThingInABodyWhateverKindOfThingItIs() {
    IllegalArgumentException legalAndFact = assertThrows(IllegalArgumentException.class,
        () -> body(List.of(legal("X", 1)), List.of(fact("X", 1)), new Denials.None(), List.of()));
    assertTrue(legalAndFact.getMessage().contains("the id X is used by a legal contention and by a factual contention"), legalAndFact.getMessage());

    IllegalArgumentException legalAndDenial = assertThrows(IllegalArgumentException.class,
        () -> body(List.of(legal("X", 1)), List.of(), new Denials.Some(List.of(denial("X"))), List.of()));
    assertTrue(legalAndDenial.getMessage().contains("the id X is used by a legal contention and by a denial"), legalAndDenial.getMessage());

    IllegalArgumentException factAndDenial = assertThrows(IllegalArgumentException.class,
        () -> body(List.of(), List.of(fact("X", 1)), new Denials.Some(List.of(denial("X"))), List.of()));
    assertTrue(factAndDenial.getMessage().contains("the id X is used by a factual contention and by a denial"), factAndDenial.getMessage());
  }

  @Test
  void aContentionOrADenialWhoseIdIsOneThatTheStructureOfTheDocumentUsesIsRefused() {
    for (String id : List.of("identity", "identity_1", "a", "a_unsigned", "a_signed", "a_verification", "b", "b_lead", "b_lead_1", "b_lead_2", "b_1", "b_1_1", "b_2", "b_3", "b_3_supported",
        "b_3_identified", "b_4", "b_4_warranted", "b_4_identified", "b_4_none", "a_signer_1", "a_signer_7", "a_signer_100")) {
      IllegalArgumentException legal = assertThrows(IllegalArgumentException.class, () -> body(List.of(legal(id, 1)), List.of(), new Denials.None(), List.of()), id);
      assertTrue(legal.getMessage().contains("the id " + id + " of a legal contention is one that the structure of the document uses"), legal.getMessage());
      IllegalArgumentException fact = assertThrows(IllegalArgumentException.class, () -> body(List.of(), List.of(fact(id, 1)), new Denials.None(), List.of()), id);
      assertTrue(fact.getMessage().contains("the id " + id + " of a factual contention is one that the structure of the document uses"), fact.getMessage());
      IllegalArgumentException denial = assertThrows(IllegalArgumentException.class, () -> body(List.of(), List.of(), new Denials.Some(List.of(denial(id))), List.of()), id);
      assertTrue(denial.getMessage().contains("the id " + id + " of a denial is one that the structure of the document uses"), denial.getMessage());
    }
  }

  @Test
  void anIdThatOnlyLooksLikeOneThatTheStructureUsesIsAnIdLikeAnyOther() {
    for (String id : List.of("Identity", "A", "B_2", "a_signer", "a_signer_", "a_signer_x", "a_signer_1x", "xa_signer_1", "b_5", "b_3_other", "identity-1", "a.s1")) {
      assertDoesNotThrow(() -> body(List.of(legal(id, 1)), List.of(fact(id + "-F", 1)), new Denials.Some(List.of(denial(id + "-D"))), List.of()), id);
    }
  }

  @Test
  void theIdsOfABodyAreTheIdsOfItsContentionsAndItsDenials() {
    assertEquals(Set.of(), body(List.of(), List.of(), new Denials.None(), List.of()).ids());
    assertEquals(Set.of("L1", "F1", "D1"), body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.Some(List.of(denial("D1"))), List.of()).ids());
    assertEquals(Set.of("L1", "F1"), body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.NoneStated(Statement.of("none")), List.of()).ids());
  }

  @Test
  void theRefusalOfAnIdOfTwoKindsNamesTheSmallestSuchIdWhateverTheOrderOfTheContentions() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> body(List.of(legal("Z", 1), legal("B", 2)), List.of(fact("B", 1), fact("Z", 2)), new Denials.None(), List.of()));
    assertTrue(e.getMessage().contains("the id B is used by"), e.getMessage());
  }

  @Test
  void theSameIdsOfDifferentKindsInDifferentBodiesAreDifferentThings() {
    assertDoesNotThrow(() -> body(List.of(legal("X", 1)), List.of(), new Denials.None(), List.of()));
    assertDoesNotThrow(() -> body(List.of(), List.of(fact("X", 1)), new Denials.None(), List.of()));
    assertDoesNotThrow(() -> body(List.of(), List.of(), new Denials.Some(List.of(denial("X"))), List.of()));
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

  // ------------------------------------------------------------------------------------------------ the references between contentions

  @Test
  void aBodyWhoseContentionsNameEachOtherOfEveryKindIsBuiltAndHoldsTheReferencesAsASet() {
    Set<Reference> references = Set.of(Samples.names(Samples.legalRef("L2"), Samples.legalRef("L1")), Samples.names(Samples.legalRef("L2"), Samples.factRef("F1")),
        Samples.names(Samples.factRef("F2"), Samples.factRef("F1")), Samples.names(Samples.factRef("F2"), Samples.legalRef("L1")));
    Body b = assertDoesNotThrow(() -> Samples.body(List.of(legal("L1", 1), legal("L2", 2)), List.of(fact("F1", 1), fact("F2", 2)), new Denials.None(), List.of(), references));
    assertEquals(references, b.references());
    assertEquals(Set.of(), body(List.of(legal("L1", 1)), List.of(), new Denials.None(), List.of()).references(), "a body whose contentions name no other has no references");
  }

  @Test
  void aReferenceToALegalContentionThatThePaperDoesNotHaveIsRefused() {
    IllegalArgumentException to = assertThrows(IllegalArgumentException.class,
        () -> Samples.body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.None(), List.of(), Set.of(Samples.names(Samples.factRef("F1"), Samples.legalRef("L9")))));
    assertTrue(to.getMessage().contains("a reference names the legal contention L9, which the paper does not have"), to.getMessage());
    IllegalArgumentException from = assertThrows(IllegalArgumentException.class,
        () -> Samples.body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.None(), List.of(), Set.of(Samples.names(Samples.legalRef("L9"), Samples.factRef("F1")))));
    assertTrue(from.getMessage().contains("a reference names the legal contention L9, which the paper does not have"), from.getMessage());
  }

  @Test
  void aReferenceToAFactualContentionThatThePaperDoesNotHaveIsRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> Samples.body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.None(), List.of(), Set.of(Samples.names(Samples.legalRef("L1"), Samples.factRef("F9")))));
    assertTrue(e.getMessage().contains("a reference names the factual contention F9, which the paper does not have"), e.getMessage());
  }

  @Test
  void aReferenceNamesAContentionOfTheKindThatItSaysAndNotAnotherThatHasTheSameId() {
    // the id of a legal contention is not that of a factual one in the same body: a legal contention that is typed as a factual one is not the factual contention that the body has
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
        () -> Samples.body(List.of(legal("L1", 1), legal("L2", 2)), List.of(fact("F1", 1)), new Denials.None(), List.of(), Set.of(Samples.names(Samples.factRef("F1"), Samples.factRef("L2")))));
    assertTrue(e.getMessage().contains("a reference names the factual contention L2, which the paper does not have"), e.getMessage());
    IllegalArgumentException denial = assertThrows(IllegalArgumentException.class,
        () -> Samples.body(List.of(legal("L1", 1)), List.of(), new Denials.Some(List.of(denial("D1"))), List.of(), Set.of(Samples.names(Samples.legalRef("L1"), Samples.legalRef("D1")))));
    assertTrue(denial.getMessage().contains("the legal contention D1"), "a denial is not a contention that a text names: " + denial.getMessage());
  }

  @Test
  void aReferenceWhenThePaperHasNoContentionsAtAllIsRefused() {
    assertThrows(IllegalArgumentException.class, () -> Samples.body(List.of(), List.of(), new Denials.None(), List.of(), Set.of(Samples.names(Samples.legalRef("L2"), Samples.legalRef("L1")))));
  }

  @Test
  void theReferencesAreCopiedSoTheBodyDoesNotFollowTheSetItWasGiven() {
    Set<Reference> given = new java.util.HashSet<>(Set.of(Samples.names(Samples.legalRef("L2"), Samples.legalRef("L1"))));
    Body b = Samples.body(List.of(legal("L1", 1), legal("L2", 2)), List.of(), new Denials.None(), List.of(), given);
    given.clear();
    assertEquals(1, b.references().size());
    assertThrows(UnsupportedOperationException.class, () -> b.references().clear());
    assertThrows(NullPointerException.class, () -> Samples.body(List.of(), List.of(), new Denials.None(), List.of(), (Set<Reference>) null));
  }

  @Test
  void theReferencesAreAPartOfWhatABodyIsAndTheirOrderIsNot() {
    Reference first = Samples.names(Samples.legalRef("L2"), Samples.legalRef("L1"));
    Reference second = Samples.names(Samples.factRef("F2"), Samples.factRef("F1"));
    Body a = Samples.body(List.of(legal("L1", 1), legal("L2", 2)), List.of(fact("F1", 1), fact("F2", 2)), new Denials.None(), List.of(), Set.of(first, second));
    Body b = Samples.body(List.of(legal("L1", 1), legal("L2", 2)), List.of(fact("F1", 1), fact("F2", 2)), new Denials.None(), List.of(), new java.util.LinkedHashSet<>(List.of(second, first)));
    assertEquals(a, b);
    assertEquals(a.hashCode(), b.hashCode());
    assertNotEquals(a, Samples.body(List.of(legal("L1", 1), legal("L2", 2)), List.of(fact("F1", 1), fact("F2", 2)), new Denials.None(), List.of(), Set.of(first)));
  }

  @Test
  void denialsThatAreNotListedAreNotCheckedForIds() {
    assertDoesNotThrow(() -> body(List.of(), List.of(), new Denials.None(), List.of()));
    assertDoesNotThrow(() -> body(List.of(), List.of(), new Denials.NoneStated(Samples.s("The paper denies nothing (a placeholder).")), List.of()));
  }

  @Test
  void factsOnTopicsAreTheIdsOfTheFactsThatCarryAnyOfTheTopicsAndNoTopicSelectsAFactThatHasNone() {
    Body b = body(List.of(), List.of(fact("F1", 1, "restraint"), fact("F2", 2, "disclosure", "record"), fact("F3", 3)), new Denials.None(), List.of());
    assertEquals(Set.of(new FactId("F1")), b.factsOnTopics(Set.of("restraint")));
    assertEquals(Set.of(new FactId("F2")), b.factsOnTopics(Set.of("record", "nothing")));
    assertEquals(Set.of(new FactId("F1"), new FactId("F2")), b.factsOnTopics(Set.of("restraint", "disclosure")));
    assertEquals(Set.of(new FactId("F1"), new FactId("F2")), b.factsOnTopics(Set.of("restraint", "disclosure", "record")), "a fact that carries two of the topics is in once");
    assertEquals(Set.of(), b.factsOnTopics(Set.of("nothing")));
    assertEquals(Set.of(), b.factsOnTopics(Set.of()));
    assertEquals(Set.of(), body(List.of(), List.of(), new Denials.None(), List.of()).factsOnTopics(Set.of("restraint")));
    assertThrows(NullPointerException.class, () -> b.factsOnTopics(null));
    assertThrows(UnsupportedOperationException.class, () -> b.factsOnTopics(Set.of("restraint")).clear());
  }

  @Test
  void theSignersAccountOfTheInquiryIsOptionalAndTheConstructorWithoutItGivesNone() {
    Body without = body(List.of(), List.of(), new Denials.None(), List.of());
    assertEquals(Optional.empty(), without.inquiry());
    Body with = new Body(without.purpose(), without.legal(), without.facts(), without.denials(), without.links(), without.verification(),
        Optional.of(Samples.s("The signer read the record and asked the witness (a placeholder).")), without.references());
    assertEquals(Optional.of(Samples.s("The signer read the record and asked the witness (a placeholder).")), with.inquiry());
    assertNotEquals(without, with, "the account is part of what a body is");
    assertThrows(NullPointerException.class, () -> new Body(without.purpose(), without.legal(), without.facts(), without.denials(), without.links(), without.verification(), null, without.references()));
    assertThrows(IllegalArgumentException.class, () -> Samples.s("   "), "an account that says nothing is not an account: the statement refuses it");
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
