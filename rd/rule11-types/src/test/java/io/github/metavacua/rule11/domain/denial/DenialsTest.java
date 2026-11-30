package io.github.metavacua.rule11.domain.denial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.domain.factual.Identification;
import io.github.metavacua.rule11.shared.NonEmpty;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Rule 11(b)(4): "the denials of factual contentions are warranted on the evidence or, if specifically so identified, are reasonably based on belief or a
 * lack of information". A denial has a basis of one of the rule's two kinds; a paper has no denials, says that it has none, or has at least one.
 */
class DenialsTest {

  private static final DenialBasis ON_EVIDENCE = new WarrantedOnEvidence(NonEmpty.of(EvidenceLink.of(Samples.evidence("EV1", "an item (a placeholder)"))));
  private static final DenialBasis ON_BELIEF = new BeliefOrLackOfInformation(Identification.of(Statement.of("a belief (a placeholder)")));

  @Test
  void aDenialIsWarrantedOnTheEvidenceOrReasonablyBasedOnBeliefAndThereIsNoThird() {
    assertEquals(Set.of(WarrantedOnEvidence.class, BeliefOrLackOfInformation.class), Set.of(DenialBasis.class.getPermittedSubclasses()));
    List<String> kinds = Stream.of(ON_EVIDENCE, ON_BELIEF).map(b -> switch (b) {
      case WarrantedOnEvidence w -> "evidence " + w.evidence().size();
      case BeliefOrLackOfInformation l -> "belief " + l.identification().what().text();
    }).toList();
    assertEquals(List.of("evidence 1", "belief a belief (a placeholder)"), kinds);
  }

  @Test
  void aDenialNeedsAnIdWhatItDeniesAndABasis() {
    Denial d = Samples.denial("D1", "A denial (a placeholder).", ON_BELIEF);
    assertEquals(new DenialId("D1"), d.id());
    assertEquals(Statement.of("A denial (a placeholder)."), d.denies());
    assertEquals(ON_BELIEF, d.basis());
    assertThrows(NullPointerException.class, () -> new Denial(new DenialId("D1"), Statement.of("x"), null));
  }

  @Test
  void aPaperHasNoDenialsOrSaysItHasNoneOrHasAtLeastOne() {
    assertEquals(Set.of(Denials.None.class, Denials.NoneStated.class, Denials.Some.class), Set.of(Denials.class.getPermittedSubclasses()));
    Denials none = new Denials.None();
    Denials noneStated = new Denials.NoneStated(Statement.of("The paper denies no contention (a placeholder)."));
    Denials some = new Denials.Some(NonEmpty.of(Samples.denial("D1", "A denial (a placeholder).", ON_EVIDENCE)));
    List<String> kinds = Stream.of(none, noneStated, some).map(d -> switch (d) {
      case Denials.None n -> "none";
      case Denials.NoneStated s -> "none stated: " + s.statement().text();
      case Denials.Some s -> "some: " + s.denials().size();
    }).toList();
    assertEquals(List.of("none", "none stated: The paper denies no contention (a placeholder).", "some: 1"), kinds);
  }

  @Test
  void aPaperThatListsDenialsListsAtLeastOneAndKeepsTheirOrder() {
    Denial first = Samples.denial("D1", "First (a placeholder).", ON_EVIDENCE);
    Denial second = Samples.denial("D2", "Second (a placeholder).", ON_BELIEF);
    assertEquals(List.of(second, first), new Denials.Some(NonEmpty.of(second, first)).denials().toList());
    assertThrows(NullPointerException.class, () -> new Denials.Some(null));
    assertThrows(NullPointerException.class, () -> new Denials.NoneStated(null));
  }
}
