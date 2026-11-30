package io.github.metavacua.rule11.compose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.document.DocumentWalk;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * Composing is a function of the paper: the same paper composed twice, by the same composer or by two, gives equal documents, the same text, the same
 * digest, and the same walk of nodes in the same order. Nothing in a document comes from the clock, from the order of a hash table, or from the machine.
 */
class ComposerDeterminismTest {

  @TestFactory
  Stream<DynamicTest> composingTheSamePaperTwiceGivesEqualDocuments() {
    return TestPapers.all().entrySet().stream().map(e -> dynamicTest(e.getKey(), () -> {
      UnsignedPaper<Frcp11> paper = e.getValue();
      Rule11Composer one = new Rule11Composer();
      Document<?> first = one.compose(paper);
      Document<?> again = one.compose(paper);
      Document<?> other = new Rule11Composer().compose(paper);
      assertEquals(first, again);
      assertEquals(first, other);
      assertEquals(first.hashCode(), other.hashCode());
    }));
  }

  @TestFactory
  Stream<DynamicTest> composingTheSameSignedPaperTwiceGivesEqualDocumentsAndTheSameDigest() {
    return TestPapers.all().entrySet().stream().map(e -> dynamicTest(e.getKey(), () -> {
      var signed = Fixtures.signed(e.getValue());
      var first = new Rule11Composer().compose(signed);
      var again = new Rule11Composer().compose(signed);
      assertEquals(first, again);
      assertEquals(first.signedContent(), again.signedContent());
      assertEquals(first.contentDigest(), again.contentDigest());
    }));
  }

  @TestFactory
  Stream<DynamicTest> theWalkOfTheNodesOfTwoCompositionsIsTheSameInTheSameOrder() {
    return TestPapers.all().entrySet().stream().map(e -> dynamicTest(e.getKey(), () -> {
      Document<? extends SignaturePart> first = new Rule11Composer().compose(e.getValue());
      Document<? extends SignaturePart> second = new Rule11Composer().compose(e.getValue());
      assertEquals(new DocumentWalk(first).nodes().stream().map(n -> n.id()).toList(), new DocumentWalk(second).nodes().stream().map(n -> n.id()).toList());
      assertEquals(new DocumentWalk(first).sentences().stream().map(s -> s.text()).toList(), new DocumentWalk(second).sentences().stream().map(s -> s.text()).toList());
    }));
  }

  @Test
  void aPaperAndTheSamePaperBuiltAgainAreComposedToEqualDocuments() {
    assertEquals(new Rule11Composer().compose(Fixtures.everyKind()), new Rule11Composer().compose(Fixtures.everyKind()));
    assertEquals(new Rule11Composer().compose(PaperRecipe.base().unsigned()), new Rule11Composer().compose(PaperRecipe.base().unsigned()));
  }

  @Test
  void differentPapersAreComposedToDifferentDocuments() {
    var papers = TestPapers.all().values().stream().toList();
    for (int i = 0; i < papers.size(); i++) {
      for (int j = i + 1; j < papers.size(); j++) {
        assertNotEquals(new Rule11Composer().compose(papers.get(i)), new Rule11Composer().compose(papers.get(j)), "papers " + i + " and " + j + " have the same document");
      }
    }
    assertTrue(papers.size() >= 10);
  }
}
