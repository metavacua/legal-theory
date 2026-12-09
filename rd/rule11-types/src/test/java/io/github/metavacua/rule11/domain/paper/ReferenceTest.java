package io.github.metavacua.rule11.domain.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.legal.ContentionId;

/**
 * {@link Reference} and {@link ContentionRef}: the text of one contention names another by its number, and the preparer types which contention that is, a legal one or a
 * factual one. A contention does not name itself. Whether the two exist in a paper is the body's to say ({@code BodyTest}).
 */
class ReferenceTest {

  @Test
  void aContentionIsNamedByItsKindAndItsId() {
    ContentionRef legal = Samples.legalRef("C1");
    ContentionRef fact = Samples.factRef("C1");
    assertEquals(new ContentionId("C1"), legal.id());
    assertEquals(new FactId("C1"), fact.id());
    assertNotEquals(legal, fact, "a legal contention and a factual contention are not the same thing for having the same id: the type says which one a text names");
    assertEquals(Samples.legalRef("C1"), legal);
    assertEquals(Samples.legalRef("C1").hashCode(), legal.hashCode());
  }

  @Test
  void aReferenceIsFromOneContentionToAnother() {
    Reference reference = Samples.names(Samples.legalRef("L2"), Samples.factRef("F1"));
    assertEquals(Samples.legalRef("L2"), reference.from());
    assertEquals(Samples.factRef("F1"), reference.to());
    assertNotEquals(reference, Samples.names(Samples.factRef("F1"), Samples.legalRef("L2")), "naming is not symmetric");
    assertEquals(reference, Samples.names(Samples.legalRef("L2"), Samples.factRef("F1")));
  }

  @Test
  void aContentionThatNamesItselfIsRefused() {
    IllegalArgumentException legal = assertThrows(IllegalArgumentException.class, () -> Samples.names(Samples.legalRef("L1"), Samples.legalRef("L1")));
    assertTrue(legal.getMessage().contains("a contention does not name itself: L1"), legal.getMessage());
    assertThrows(IllegalArgumentException.class, () -> Samples.names(Samples.factRef("F1"), Samples.factRef("F1")));
  }

  @Test
  void aLegalAndAFactualContentionThatShareAnIdAreTwoContentionsToTheTypeAndNotAContentionThatNamesItself() {
    // the type does not know the body: it takes the two as two. A body has one thing under an id, and refuses a paper that has both (BodyTest), so no body has this reference.
    Reference reference = Samples.names(Samples.legalRef("C1"), Samples.factRef("C1"));
    assertNotEquals(reference.from(), reference.to());
  }

  @Test
  void aReferenceNeedsBothEnds() {
    assertThrows(NullPointerException.class, () -> new Reference(null, Samples.factRef("F1")));
    assertThrows(NullPointerException.class, () -> new Reference(Samples.legalRef("L1"), null));
    assertThrows(NullPointerException.class, () -> new ContentionRef.Legal(null));
    assertThrows(NullPointerException.class, () -> new ContentionRef.Factual(null));
  }
}
