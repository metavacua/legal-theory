package io.github.metavacua.rule11.domain.paper;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.shared.StructureId;

/**
 * A node of a document has one id, and a document refuses two nodes that have the same. What a paper holds (a contention, a denial, the paper) must therefore not be called
 * as the structure of the document calls a node of its own, or the paper would be stored, loaded and equal to itself and would have no document. {@code Body} refuses it for a
 * contention and a denial ({@code BodyTest} has the cases of each kind), a paper id refuses it, and the content of a paper refuses a contention or a denial that has the id of the paper.
 */
class StructureIdsTest {

  private static final ExistingLaw LAW = new ExistingLaw(List.of(Samples.authority("AU1", "A statute (a placeholder)")));

  @TestFactory
  Stream<DynamicTest> aPaperIsNotCalledAsTheStructureOfADocumentCallsANode() {
    return Stream.of("identity", "a", "b", "b_2", "b_4_none", "a_signer_1", "a_signer_30").map(id -> dynamicTest(id, () -> {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new PaperId(id));
      assertTrue(e.getMessage().contains("a paper id is not one that the structure of a document uses for a node of its own: '" + id + "'"), e.getMessage());
    }));
  }

  @Test
  void aPaperIdThatOnlyLooksLikeOneThatTheStructureUsesIsAPaperIdLikeAnyOther() {
    for (String id : List.of("Identity", "A", "B_2", "a_signer", "a_signer_x", "b_5", "P1", "S1", "FX1")) assertDoesNotThrow(() -> new PaperId(id), id);
  }

  @TestFactory
  Stream<DynamicTest> aContentionOrADenialThatHasTheIdOfThePaperIsRefusedByTheContentOfThePaper() {
    return Stream.of("legal contention", "factual contention", "denial").map(kind -> dynamicTest(kind, () -> {
      Body body = switch (kind) {
        case "legal contention" -> Samples.body(List.of(Samples.legal("S1", 1, "A legal contention (a placeholder).", LAW)), List.of(), new Denials.None(), List.of(), new NotRequired());
        case "factual contention" -> Samples.bodyOfFacts(Samples.fact("S1", 1, "A fact (a placeholder).", Samples.evidenced(Samples.evidence("EV1", "a page (a placeholder)"))));
        default -> Samples.body(List.of(), List.of(), new Denials.Some(List.of(Samples.denial("S1", "A denial (a placeholder).",
            new io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation(io.github.metavacua.rule11.shared.Statement.of("a belief"))))), List.of(), new NotRequired());
      };
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new PaperContent<>(new Frcp11(), Samples.header("S1", PaperCategory.PLEADING), body));
      assertTrue(e.getMessage().contains("the id S1 is the id of the paper and of a contention or a denial of it"), e.getMessage());
      assertDoesNotThrow(() -> new PaperContent<>(new Frcp11(), Samples.header("S2", PaperCategory.PLEADING), body), "the same body in a paper of another id is a paper");
    }));
  }

  @Test
  void theIdsOfABodyAreWhatThePaperIdIsComparedWith() {
    assertEquals(Set.of("S1"), Samples.bodyOfFacts(Samples.fact("S1", 1, "A fact (a placeholder).", Samples.evidenced(Samples.evidence("EV1", "a page (a placeholder)")))).ids());
  }
}
