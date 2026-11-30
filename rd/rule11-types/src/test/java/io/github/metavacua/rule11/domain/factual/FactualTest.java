package io.github.metavacua.rule11.domain.factual;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Rule 11(b)(3): "the factual contentions have evidentiary support or, if specifically so identified, will likely have evidentiary support after a
 * reasonable opportunity for further investigation or discovery". A factual contention has evidence or an identification, and no third thing.
 */
class FactualTest {

  private static final EvidenceItem ITEM = Samples.evidence("EV1", "an item of evidence (a placeholder)");

  private static FactualContention contention(int number) {
    return new FactualContention(new FactId("F1"), number, Statement.of("A fact (a placeholder)."), Evidenced.by(List.of(EvidenceLink.of(ITEM))));
  }

  @TestFactory
  Stream<DynamicTest> aFactualContentionIsNumberedFromOne() {
    return Stream.of(0, -1, Integer.MIN_VALUE).map(n -> dynamicTest("number " + n + " is refused", () -> {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> contention(n));
      assertTrue(e.getMessage().contains("numbered from 1"), e.getMessage());
    }));
  }

  @TestFactory
  Stream<DynamicTest> anyNumberFromOneUpIsAccepted() {
    return Stream.of(1, 2, Integer.MAX_VALUE).map(n -> dynamicTest("number " + n, () -> assertEquals(n, assertDoesNotThrow(() -> contention(n)).number())));
  }

  @Test
  void aFactualContentionHasTopicsOfItsOwnThatAreCopiedAndNeverBlank() {
    FactualContention plain = contention(1);
    assertEquals(Set.of(), plain.topics());
    assertEquals(plain, new FactualContention(plain.id(), 1, plain.text(), plain.support(), Set.of()), "the constructor without topics is the one with none");

    Set<String> given = new HashSet<>(Set.of("restraint", "disclosure"));
    FactualContention on = new FactualContention(plain.id(), 1, plain.text(), plain.support(), given);
    given.add("record");
    assertEquals(Set.of("restraint", "disclosure"), on.topics(), "the topics are copied");
    assertThrows(UnsupportedOperationException.class, () -> on.topics().add("record"));

    assertThrows(NullPointerException.class, () -> new FactualContention(plain.id(), 1, plain.text(), plain.support(), null));
    for (String blank : List.of("", " ", " \t\n", " "))
      assertThrows(IllegalArgumentException.class, () -> new FactualContention(plain.id(), 1, plain.text(), plain.support(), Set.of(blank)), "topic '" + blank + "'");
    assertNotEquals(plain, on, "the topics are part of what a contention is");
  }

  @Test
  void supportIsEvidencedOrAnticipatedAndThereIsNoThird() {
    assertEquals(Set.of(Evidenced.class, Anticipated.class), Set.of(FactSupport.class.getPermittedSubclasses()));
    FactSupport evidenced = Evidenced.by(List.of(EvidenceLink.of(ITEM)));
    FactSupport anticipated = new Anticipated(List.of(Identification.of(Statement.of("the report"))), Optional.empty());
    List<String> kinds = Stream.of(evidenced, anticipated).map(s -> switch (s) {
      case Evidenced e -> "evidenced by " + e.evidence().size();
      case Anticipated a -> "anticipated, identified " + a.identifications().size();
    }).toList();
    assertEquals(List.of("evidenced by 1", "anticipated, identified 1"), kinds);
  }

  @Test
  void evidencedByHasNoFurtherIdentificationAndTheConstructorMayAddSome() {
    List<EvidenceLink> links = List.of(EvidenceLink.of(ITEM));
    assertEquals(List.of(), Evidenced.by(links).furtherIdentified());
    Identification more = Identification.of(Statement.of("more"));
    assertEquals(List.of(more), new Evidenced(links, List.of(more)).furtherIdentified());
    assertThrows(NullPointerException.class, () -> new Evidenced(null, List.of()));
  }

  @Test
  void anIdentificationStatesWhatIsIdentifiedAndMayStateWhyAndHow() {
    Identification bare = Identification.of(Statement.of("the log"));
    assertEquals(Statement.of("the log"), bare.what());
    assertEquals(Optional.empty(), bare.whyLikely());
    assertEquals(Optional.empty(), bare.plan());
    Identification full = new Identification(Statement.of("the log"), Optional.of(Statement.of("it was kept")), Optional.of(Statement.of("a subpoena")));
    List<String> stated = Stream.of(full.whyLikely(), full.plan(), bare.plan()).map(d -> d.map(Statement::text).orElse("not stated")).toList();
    assertEquals(List.of("it was kept", "a subpoena", "not stated"), stated);
  }

  @Test
  void anAnticipatedContentionNeedsAtLeastOneIdentificationAndMayNameWhereItIsMade() {
    Identification id = Identification.of(Statement.of("the report"));
    SourceRef source = new SourceRef("position 6", Optional.of("evidence/position-6.md"));
    Anticipated anticipated = new Anticipated(List.of(id, Identification.of(Statement.of("the log"))), Optional.of(source));
    assertEquals(2, anticipated.identifications().size());
    assertEquals(Optional.of(source), anticipated.source());
    assertEquals("position 6", source.label());
    assertEquals(Optional.of("evidence/position-6.md"), source.href());
    assertThrows(NullPointerException.class, () -> new Anticipated(null, Optional.empty()));
    assertThrows(IllegalArgumentException.class, () -> new SourceRef("", Optional.empty()));
    // a link that is there says something: blank text is not a link, and not the absence of one either
    for (String blank : List.of("", " ", " \t\n")) assertThrows(IllegalArgumentException.class, () -> new SourceRef("a label", Optional.of(blank)), "link '" + blank + "'");
  }

  @Test
  void anItemOfEvidenceIsDescribedAndLocatedAndAnEvidenceLinkMayCarryTheDerivation() {
    EvidenceLink plain = EvidenceLink.of(ITEM);
    assertEquals(ITEM, plain.item());
    assertEquals(Optional.empty(), plain.derivation());
    EvidenceLink derived = new EvidenceLink(ITEM, Optional.of(Statement.of("a query (a placeholder)")));
    assertEquals(Optional.of(Statement.of("a query (a placeholder)")), derived.derivation());
    assertEquals(new EvidenceId("EV1"), ITEM.id());
    assertEquals(EvidenceKind.WEB_PAGE, ITEM.kind());
    assertEquals("https://example.invalid/EV1", ITEM.source());
    assertEquals(Optional.empty(), ITEM.locator());
    assertEquals(Optional.of("section 2"), new EvidenceItem(new EvidenceId("EV3"), EvidenceKind.WEB_PAGE, Statement.of("x"), "https://example.invalid/x", Optional.of("section 2"),
        Optional.empty(), Optional.empty(), false).locator());
    assertThrows(IllegalArgumentException.class, () -> new EvidenceItem(new EvidenceId("EV2"), EvidenceKind.WEB_PAGE, Statement.of("x"), " ", Optional.empty(), Optional.empty(), Optional.empty(), false));
    // a locator that is there says something: blank text is not a locator, and not the absence of one either
    for (String blank : List.of("", " ", " \t\n"))
      assertThrows(IllegalArgumentException.class, () -> new EvidenceItem(new EvidenceId("EV2"), EvidenceKind.WEB_PAGE, Statement.of("x"), "https://example.invalid/x", Optional.of(blank),
          Optional.empty(), Optional.empty(), false), "locator '" + blank + "'");
  }
}
