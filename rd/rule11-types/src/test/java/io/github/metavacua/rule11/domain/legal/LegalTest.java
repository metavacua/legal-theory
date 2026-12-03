package io.github.metavacua.rule11.domain.legal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.net.URI;
import java.util.ArrayList;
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
 * Rule 11(b)(2): "the claims, defenses, and other legal contentions are warranted by existing law or by a nonfrivolous argument for extending, modifying,
 * or reversing existing law or for establishing new law". A legal contention has at least one warrant, and a warrant is existing law or an argument.
 */
class LegalTest {

  private static final Authority STATUTE = Samples.authority("AU1", "A statute (a placeholder)");
  private static final Warrant EXISTING = new ExistingLaw(List.of(STATUTE));
  private static final Warrant ARGUMENT = new NonfrivolousArgument(ArgumentMode.MODIFY, Statement.of("a nonfrivolous argument (a placeholder)"), List.of());

  private static LegalContention contention(int number) {
    return new LegalContention(new ContentionId("L1"), number, ContentionKind.DEFENSE, Optional.empty(), Statement.of("A contention (a placeholder)."), List.of(EXISTING));
  }

  @TestFactory
  Stream<DynamicTest> aContentionIsNumberedFromOne() {
    return Stream.of(0, -1, -100, Integer.MIN_VALUE).map(n -> dynamicTest("number " + n + " is refused", () -> {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> contention(n));
      assertTrue(e.getMessage().contains("numbered from 1"), e.getMessage());
      assertTrue(e.getMessage().contains(String.valueOf(n)), e.getMessage());
    }));
  }

  @TestFactory
  Stream<DynamicTest> anyNumberFromOneUpIsAccepted() {
    return Stream.of(1, 2, 99, Integer.MAX_VALUE).map(n -> dynamicTest("number " + n, () -> assertEquals(n, assertDoesNotThrow(() -> contention(n)).number())));
  }

  @Test
  void aLegalContentionNeedsAtLeastOneWarrantAndKeepsThemInOrder() {
    LegalContention both = new LegalContention(new ContentionId("L1"), 1, ContentionKind.CLAIM, Optional.of(Statement.of("A heading (a placeholder)")),
        Statement.of("A claim (a placeholder)."), List.of(ARGUMENT, EXISTING));
    assertEquals(List.of(ARGUMENT, EXISTING), both.warrants());
    assertEquals(Optional.of(Statement.of("A heading (a placeholder)")), both.heading());
    assertThrows(IllegalArgumentException.class, () -> new LegalContention(new ContentionId("L1"), 1, ContentionKind.CLAIM, Optional.empty(), Statement.of("A claim (a placeholder)."), List.of()),
        "a contention with no warrant cannot be built");
  }

  @Test
  void aWarrantIsExistingLawOrANonfrivolousArgumentAndThereIsNoThird() {
    assertEquals(Set.of(ExistingLaw.class, NonfrivolousArgument.class), Set.of(Warrant.class.getPermittedSubclasses()));
    List<String> kinds = new ArrayList<>();
    for (Warrant w : List.of(EXISTING, ARGUMENT)) {
      kinds.add(switch (w) {
        case ExistingLaw e -> "existing law, " + e.authorities().size() + " authority";
        case NonfrivolousArgument n -> "argument for " + n.mode();
      });
    }
    assertEquals(List.of("existing law, 1 authority", "argument for MODIFY"), kinds);
  }

  @Test
  void existingLawNeedsAtLeastOneAuthorityAndAnArgumentMayHaveNoAnchors() {
    assertEquals(2, new ExistingLaw(List.of(STATUTE, Samples.authority("AU2", "Another statute (a placeholder)"))).authorities().size());
    assertThrows(NullPointerException.class, () -> new ExistingLaw(null));
    assertEquals(List.of(), ((NonfrivolousArgument) ARGUMENT).anchors());
    NonfrivolousArgument anchored = new NonfrivolousArgument(ArgumentMode.REVERSE, Statement.of("an argument (a placeholder)"), List.of(STATUTE));
    assertEquals(List.of(STATUTE), anchored.anchors());
    assertEquals(ArgumentMode.REVERSE, anchored.mode());
  }

  @Test
  void anAuthorityHasAnIdAKindACitationAndMayHaveALink() {
    Authority linked = Samples.linkedAuthority("AU2", "A case (a placeholder)", "https://example.invalid/case");
    assertEquals(new AuthorityId("AU2"), linked.id());
    assertEquals(AuthorityKind.CASE, linked.kind());
    assertEquals("A case (a placeholder)", linked.citation());
    assertEquals(Optional.of(URI.create("https://example.invalid/case")), linked.url());
    assertEquals(Optional.empty(), STATUTE.url());
    assertThrows(IllegalArgumentException.class, () -> new Authority(new AuthorityId("AU3"), AuthorityKind.RULE, " ", Optional.empty()));
  }

  @Test
  void thereAreFourModesOfAnArgument() {
    assertEquals(4, ArgumentMode.values().length);
    for (ArgumentMode mode : ArgumentMode.values()) {
      assertEquals(mode, new NonfrivolousArgument(mode, Statement.of("x"), List.of()).mode());
    }
  }
}
