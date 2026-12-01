package io.github.metavacua.rule11.domain.factual;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.net.URI;
import java.util.Arrays;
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
import io.github.metavacua.rule11.support.EvidenceLinks;

/**
 * Rule 11(b)(3): "the factual contentions have evidentiary support or, if specifically so identified, will likely have evidentiary support after a
 * reasonable opportunity for further investigation or discovery". A factual contention has evidence or an identification, and no third thing.
 */
class FactualTest {

  private static final EvidenceItem ITEM = Samples.evidence("EV1", "an item of evidence (a placeholder)");

  private static FactualContention contention(int number) {
    return new FactualContention(new FactId("F1"), number, Statement.of("A fact (a placeholder)."), new Evidenced(List.of(EvidenceLinks.of(ITEM))));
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
    FactSupport evidenced = new Evidenced(List.of(EvidenceLinks.of(ITEM)));
    FactSupport anticipated = new Anticipated(Optional.of(Statement.of("the report")), Optional.empty(), Optional.empty(), Optional.empty());
    List<String> kinds = Stream.of(evidenced, anticipated).map(s -> switch (s) {
      case Evidenced e -> "evidenced by " + e.evidence().size();
      case Anticipated a -> "anticipated, identifying " + a.what().map(Statement::text).orElse("nothing more");
    }).toList();
    assertEquals(List.of("evidenced by 1", "anticipated, identifying the report"), kinds);
  }

  @Test
  void anEvidencedContentionHoldsItsEvidenceAndNothingElseBecauseTheRulesTwoAlternativesAreExclusive() {
    assertEquals(List.of("evidence"), Arrays.stream(Evidenced.class.getRecordComponents()).map(c -> c.getName()).toList());
    List<EvidenceLink> links = List.of(EvidenceLinks.of(ITEM));
    assertEquals(links, new Evidenced(links).evidence());
    assertThrows(NullPointerException.class, () -> new Evidenced(null));
    assertThrows(IllegalArgumentException.class, () -> new Evidenced(List.of()));
  }

  @Test
  void anAnticipatedContentionIsTheSpecificIdentificationItselfAndEverythingItStatesBeyondTheContentionsOwnSentenceIsOptional() {
    Anticipated nothingMore = new Anticipated(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    assertEquals(Optional.empty(), nothingMore.what());
    assertEquals(Optional.empty(), nothingMore.whyLikely());
    assertEquals(Optional.empty(), nothingMore.plan());
    assertEquals(Optional.empty(), nothingMore.source());
    Anticipated full = new Anticipated(Optional.of(Statement.of("the log")), Optional.of(Statement.of("it was kept")), Optional.of(Statement.of("a subpoena")), Optional.empty());
    List<String> stated = Stream.of(full.what(), full.whyLikely(), full.plan(), nothingMore.plan()).map(d -> d.map(Statement::text).orElse("not stated")).toList();
    assertEquals(List.of("the log", "it was kept", "a subpoena", "not stated"), stated);
    assertEquals(List.of("what", "whyLikely", "plan", "source"), Arrays.stream(Anticipated.class.getRecordComponents()).map(c -> c.getName()).toList());
  }

  @Test
  void anAnticipatedContentionMayNameWhereTheIdentificationIsMade() {
    SourceRef source = new SourceRef("position 6", Optional.of(URI.create("evidence/position-6.md")));
    Anticipated anticipated = new Anticipated(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(source));
    assertEquals(Optional.of(source), anticipated.source());
    assertEquals("position 6", source.label());
    assertEquals(Optional.of(URI.create("evidence/position-6.md")), source.href());
    for (int i = 0; i < 4; i++) {
      Optional<Statement> none = Optional.empty();
      int hole = i;
      assertThrows(NullPointerException.class, () -> new Anticipated(hole == 0 ? null : none, hole == 1 ? null : none, hole == 2 ? null : none, hole == 3 ? null : Optional.empty()), "component " + i);
    }
    assertThrows(IllegalArgumentException.class, () -> new SourceRef("", Optional.empty()));
    // a link that is there says something: blank text is not a link, and not the absence of one either
    for (String blank : List.of("", " ", " \t\n")) assertThrows(IllegalArgumentException.class, () -> new SourceRef("a label", Optional.of(URI.create(blank))), "link '" + blank + "'");
  }

  @Test
  void anItemOfEvidenceIsDescribedAndLocatedAndAnEvidenceLinkMayCarryTheDerivation() {
    EvidenceLink plain = EvidenceLinks.of(ITEM);
    assertEquals(ITEM, plain.item());
    assertEquals(Optional.empty(), plain.derivation());
    EvidenceLink derived = new EvidenceLink(ITEM, Optional.of(Statement.of("a query (a placeholder)")));
    assertEquals(Optional.of(Statement.of("a query (a placeholder)")), derived.derivation());
    assertEquals(new EvidenceId("EV1"), ITEM.id());
    assertEquals(EvidenceKind.WEB_PAGE, ITEM.kind());
    assertEquals(URI.create("https://example.invalid/EV1"), ITEM.source());
    assertEquals(Optional.empty(), ITEM.locator());
    assertEquals(Optional.of("section 2"), new EvidenceItem(new EvidenceId("EV3"), EvidenceKind.WEB_PAGE, Statement.of("x"), URI.create("https://example.invalid/x"), Optional.of("section 2"),
        Optional.empty(), Optional.empty(), false).locator());
    assertThrows(IllegalArgumentException.class, () -> new EvidenceItem(new EvidenceId("EV2"), EvidenceKind.WEB_PAGE, Statement.of("x"), URI.create(" "), Optional.empty(), Optional.empty(), Optional.empty(), false));
    // a locator that is there says something: blank text is not a locator, and not the absence of one either
    for (String blank : List.of("", " ", " \t\n"))
      assertThrows(IllegalArgumentException.class, () -> new EvidenceItem(new EvidenceId("EV2"), EvidenceKind.WEB_PAGE, Statement.of("x"), URI.create("https://example.invalid/x"), Optional.of(blank),
          Optional.empty(), Optional.empty(), false), "locator '" + blank + "'");
  }
}
