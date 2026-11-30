package io.github.metavacua.rule11.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/** {@link NonEmpty}: a list with a first element, so that "one or more" cannot be built with none; and immutable. */
class NonEmptyTest {

  @Test
  void ofOneElementHasThatElementAsItsHeadAndNothingAfter() {
    NonEmpty<String> one = NonEmpty.of("a");
    assertEquals("a", one.head());
    assertEquals(List.of(), one.tail());
    assertEquals(1, one.size());
    assertEquals(List.of("a"), one.toList());
  }

  @Test
  void ofSeveralKeepsTheOrderAndTheDuplicates() {
    NonEmpty<String> three = NonEmpty.of("c", "a", "c");
    assertEquals("c", three.head());
    assertEquals(List.of("a", "c"), three.tail());
    assertEquals(3, three.size());
    assertEquals(List.of("c", "a", "c"), three.toList());
    assertEquals(List.of("c", "a", "c"), three.stream().toList());
  }

  @Test
  void iteratingYieldsTheHeadFirstThenTheTailInOrder() {
    List<Integer> seen = new ArrayList<>();
    for (int n : NonEmpty.of(3, 1, 2)) seen.add(n);
    assertEquals(List.of(3, 1, 2), seen);
  }

  @Test
  void fromAnEmptyCollectionIsEmptyAndFromANonEmptyOneIsPresent() {
    assertEquals(Optional.empty(), NonEmpty.from(List.of()));
    assertEquals(Optional.empty(), NonEmpty.from(Set.of()));
    Optional<NonEmpty<String>> some = NonEmpty.from(List.of("x", "y", "z"));
    assertTrue(some.isPresent());
    assertEquals("x", some.get().head());
    assertEquals(List.of("y", "z"), some.get().tail());
  }

  @Test
  void fromTakesTheCollectionInItsIterationOrder() {
    assertEquals(List.of("b", "a", "c"), NonEmpty.from(new LinkedHashSet<>(List.of("b", "a", "c"))).orElseThrow().toList());
    assertEquals(List.of("a", "b", "c"), NonEmpty.from(new TreeSet<>(List.of("b", "a", "c"))).orElseThrow().toList());
  }

  @Test
  void fromAndOfGiveEqualValues() {
    assertEquals(NonEmpty.of(1, 2, 3), NonEmpty.from(List.of(1, 2, 3)).orElseThrow());
    assertEquals(NonEmpty.of(1, 2, 3).hashCode(), NonEmpty.from(List.of(1, 2, 3)).orElseThrow().hashCode());
    assertFalse(NonEmpty.of(1, 2, 3).equals(NonEmpty.of(1, 3, 2)), "order is part of the value");
    assertFalse(NonEmpty.of(1).equals(NonEmpty.of(1, 1)));
  }

  @Test
  void mapAppliesTheFunctionToEveryElementOnceInOrderAndKeepsTheShape() {
    List<String> applied = new ArrayList<>();
    NonEmpty<Integer> lengths = NonEmpty.of("aa", "b", "cccc").map(s -> {
      applied.add(s);
      return s.length();
    });
    assertEquals(List.of("aa", "b", "cccc"), applied);
    assertEquals(NonEmpty.of(2, 1, 4), lengths);
    assertEquals(3, lengths.size());
  }

  @Test
  void mapOfOneElementIsOneElementAndTheResultCannotBeEmpty() {
    NonEmpty<String> one = NonEmpty.of(7).map(String::valueOf);
    assertEquals(NonEmpty.of("7"), one);
  }

  @Test
  void mapCalledOnTheCountsFunctionExactlyAsOftenAsThereAreElements() {
    AtomicInteger calls = new AtomicInteger();
    NonEmpty.of(1, 2, 3, 4).map(n -> calls.incrementAndGet());
    assertEquals(4, calls.get());
  }

  @Test
  void theTailGivenToTheConstructorIsCopied() {
    List<String> tail = new ArrayList<>(List.of("b"));
    NonEmpty<String> n = new NonEmpty<>("a", tail);
    tail.add("c");
    tail.clear();
    assertEquals(List.of("b"), n.tail());
    assertEquals(List.of("a", "b"), n.toList());
  }

  @Test
  void theVarargsArrayGivenToOfIsCopied() {
    String[] array = {"b", "c"};
    NonEmpty<String> n = NonEmpty.of("a", array);
    array[0] = "changed";
    assertEquals(List.of("a", "b", "c"), n.toList());
  }

  @Test
  void theTailAndTheListViewCannotBeChanged() {
    NonEmpty<String> n = NonEmpty.of("a", "b");
    assertThrows(UnsupportedOperationException.class, () -> n.tail().add("c"));
    assertThrows(UnsupportedOperationException.class, () -> n.tail().clear());
    assertThrows(UnsupportedOperationException.class, () -> n.toList().add("c"));
    assertThrows(UnsupportedOperationException.class, () -> n.toList().set(0, "z"));
    assertEquals(List.of("a", "b"), n.toList());
  }

  @Test
  void theListViewIsACopyNotTheInternalList() {
    NonEmpty<String> n = NonEmpty.of("a", "b");
    assertNotSame(n.toList(), n.toList());
    assertEquals(n.toList(), n.toList());
  }

  @Test
  void aNullHeadIsRefused() {
    assertThrows(NullPointerException.class, () -> new NonEmpty<String>(null, List.of()));
    assertThrows(NullPointerException.class, () -> NonEmpty.of((String) null));
    assertThrows(NullPointerException.class, () -> NonEmpty.of((String) null, "b"));
  }

  @Test
  void aNullTailOrANullInTheTailIsRefused() {
    assertThrows(NullPointerException.class, () -> new NonEmpty<>("a", null));
    assertThrows(NullPointerException.class, () -> new NonEmpty<>("a", Arrays.asList("b", null)));
    assertThrows(NullPointerException.class, () -> NonEmpty.of("a", "b", null));
    assertThrows(NullPointerException.class, () -> NonEmpty.of("a", (String[]) null));
  }

  @Test
  void aNullInACollectionGivenToFromIsRefused() {
    assertThrows(NullPointerException.class, () -> NonEmpty.from(Arrays.asList(null, "b")));
    assertThrows(NullPointerException.class, () -> NonEmpty.from(Arrays.asList("a", null)));
    assertThrows(NullPointerException.class, () -> NonEmpty.from(null));
  }

  @Test
  void theHeadIsPartOfTheValueSoAnEmptyListHasNoNonEmptyForm() {
    // There is no value of NonEmpty with no element: every way in goes through a head or through from(), which says Optional.empty().
    assertEquals(Optional.empty(), NonEmpty.from(new ArrayList<String>()));
    assertEquals(1, NonEmpty.of("only").size());
  }
}
