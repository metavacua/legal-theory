package io.github.metavacua.rule11.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.factual.EvidenceId;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.legal.AuthorityId;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.paper.PaperId;

/**
 * The typed identifiers: a paper, a contention, a fact, a denial, an item of evidence and an authority each have an identifier of their own type, so that
 * one cannot be given where another is wanted. Each is an identifier (letters, digits, '.', '_' and '-', starting with a letter or a digit), and equal by value.
 */
class TypedIdsTest {

  /** One kind of identifier: how to make it from a text, and how to read its text back. */
  private record IdKind(String name, Function<String, Object> make, Function<Object, String> value) { }

  private static final List<IdKind> KINDS = List.of(
      new IdKind("PaperId", PaperId::new, o -> ((PaperId) o).value()),
      new IdKind("ContentionId", ContentionId::new, o -> ((ContentionId) o).value()),
      new IdKind("FactId", FactId::new, o -> ((FactId) o).value()),
      new IdKind("DenialId", DenialId::new, o -> ((DenialId) o).value()),
      new IdKind("EvidenceId", EvidenceId::new, o -> ((EvidenceId) o).value()),
      new IdKind("AuthorityId", AuthorityId::new, o -> ((AuthorityId) o).value()));

  private static final List<String> VALID = List.of("A", "x1", "FX-L1", "rule11b2_para_2", "AU.1-2_3", "0", "9z");
  private static final List<String> INVALID = List.of("", " ", "-a", ".a", "_a", "a b", "a/b", "a\n", "é", "(a)", "a#");

  @TestFactory
  Stream<DynamicTest> everyKindOfIdAcceptsAnIdentifierAndShowsItAsItsText() {
    return KINDS.stream().flatMap(k -> VALID.stream().map(v -> dynamicTest(k.name() + " " + v, () -> {
      Object id = k.make().apply(v);
      assertEquals(v, k.value().apply(id));
      assertEquals(v, id.toString(), "the text of an id is its value, so that origins and ids read plainly");
    })));
  }

  @TestFactory
  Stream<DynamicTest> everyKindOfIdRefusesWhatIsNotAnIdentifier() {
    return KINDS.stream().flatMap(k -> INVALID.stream().map(v -> dynamicTest(k.name() + " refuses '" + v.replace("\n", "\\n") + "'", () ->
        assertThrows(IllegalArgumentException.class, () -> k.make().apply(v)))));
  }

  @TestFactory
  Stream<DynamicTest> everyKindOfIdRefusesNull() {
    return KINDS.stream().map(k -> dynamicTest(k.name() + " refuses null", () -> assertThrows(NullPointerException.class, () -> k.make().apply(null))));
  }

  @TestFactory
  Stream<DynamicTest> everyKindOfIdIsEqualByValue() {
    return KINDS.stream().map(k -> dynamicTest(k.name() + " is equal by value", () -> {
      assertEquals(k.make().apply("same"), k.make().apply(new String("same")));
      assertEquals(k.make().apply("same").hashCode(), k.make().apply("same").hashCode());
      assertNotEquals(k.make().apply("one"), k.make().apply("two"));
    }));
  }

  @Test
  void idsOfDifferentKindsAreNeverEqualEvenWithTheSameText() {
    for (IdKind a : KINDS) {
      for (IdKind b : KINDS) {
        if (a == b) continue;
        assertNotEquals(a.make().apply("X1"), b.make().apply("X1"), a.name() + " must not equal " + b.name());
      }
    }
  }

  @Test
  void theCaseOfAnIdIsPartOfIt() {
    assertNotEquals(new PaperId("fx1"), new PaperId("FX1"));
  }
}
