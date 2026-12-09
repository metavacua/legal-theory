package io.github.metavacua.rule11.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.architecture.MainClasses;

/**
 * The compact-constructor invariants of every record of the model, tried on every record: found by reflection among the main classes of {@code shared},
 * {@code domain} and {@code document}, built from valid samples, and attacked one component at a time. A record that stores something other than what
 * it was given, that accepts a null, an empty text, or a list it does not copy, is a record that breaks design rule 2, and fails here by name, without
 * anyone having remembered to list it.
 */
class EveryRecordTest {

  private static final String ROOT = "io.github.metavacua.rule11.";

  private static final RecordSampler SAMPLER = new RecordSampler();

  private static final List<Class<?>> RECORDS = MainClasses.in(ROOT + "shared", ROOT + "domain", ROOT + "document")
      .stream().filter(Class::isRecord).sorted(Comparator.comparing(Class::getName)).toList();

  private static String name(Class<?> record) { return record.getName().substring(ROOT.length()); }

  private static String name(Class<?> record, RecordComponent component) { return name(record) + "." + component.getName(); }

  @Test
  void theModelRecordsAreFound() {
    assertTrue(RECORDS.size() >= 100, "found " + RECORDS.size() + " records");
    for (String known : List.of("shared.Statement", "shared.Sha256", "domain.paper.Body", "domain.paper.PaperContent", "document.Datum", "document.Content",
        "document.paper.Document", "domain.factual.Anticipated", "domain.denial.Denials$Some")) {
      assertTrue(RECORDS.stream().anyMatch(r -> name(r).equals(known)), known + " is not among the records found");
    }
  }

  @TestFactory
  Stream<DynamicTest> everyRecordHasAValidSampleAndIsEqualToAnotherBuiltTheSameWay() {
    return RECORDS.stream().map(r -> dynamicTest(name(r), () -> {
      Object a = SAMPLER.sampleRecord(r);
      Object b = SAMPLER.sampleRecord(r);
      assertEquals(a, b);
      assertEquals(a.hashCode(), b.hashCode());
      assertNotNull(a.toString());
    }));
  }

  @TestFactory
  Stream<DynamicTest> everyRecordKeepsWhatItIsGivenInEveryComponent() {
    return RECORDS.stream().map(r -> dynamicTest(name(r), () -> {
      Object[] given = SAMPLER.samplesOfComponents(r);
      Object record = SAMPLER.construct(r, given);
      RecordComponent[] components = r.getRecordComponents();
      for (int i = 0; i < components.length; i++) {
        assertEquals(given[i], RecordSampler.read(record, components[i]), name(r, components[i]) + " is not what was given");
      }
    }));
  }

  @TestFactory
  Stream<DynamicTest> everyReferenceComponentRefusesNull() {
    return RECORDS.stream().flatMap(r -> IntStream.range(0, r.getRecordComponents().length)
        .filter(i -> !r.getRecordComponents()[i].getType().isPrimitive())
        .mapToObj(i -> dynamicTest(name(r, r.getRecordComponents()[i]) + " refuses null", () ->
            assertThrows(NullPointerException.class, () -> SAMPLER.sampleRecordWith(r, i, null), name(r, r.getRecordComponents()[i]) + " accepted null"))));
  }

  /**
   * The packages whose records say which component was null. A null that reaches the JDK's own check, such as {@code List.copyOf(null)}, says only 'Cannot
   * invoke "java.util.Collection.toArray()" because "coll" is null', which names no component of the record; a named {@code Objects.requireNonNull} says which. The
   * records of these packages are the ones that this test can build (the model's); the records of every other package of the project are held to the same by a rule
   * about the source ({@code SourceRulesTest}: no collection is copied before a null of it is refused by name), which does not need a record to be built.
   */
  private static final List<String> NAMES_THE_NULL = List.of("shared.", "domain.", "document.");

  @TestFactory
  Stream<DynamicTest> everyReferenceComponentOfTheModelsRecordsSaysWhichComponentWasNull() {
    return RECORDS.stream().filter(r -> NAMES_THE_NULL.stream().anyMatch(p -> name(r).startsWith(p)))
        .flatMap(r -> IntStream.range(0, r.getRecordComponents().length)
            .filter(i -> !r.getRecordComponents()[i].getType().isPrimitive())
            .mapToObj(i -> dynamicTest(name(r, r.getRecordComponents()[i]) + " names itself when it is null", () -> {
              NullPointerException e = assertThrows(NullPointerException.class, () -> SAMPLER.sampleRecordWith(r, i, null));
              assertTrue(e.getMessage() != null && !e.getMessage().startsWith("Cannot "),
                  name(r, r.getRecordComponents()[i]) + " refused null with the JDK's own message, which names no component: " + e.getMessage());
            })));
  }

  @TestFactory
  Stream<DynamicTest> everyTextComponentRefusesTheEmptyAndTheBlankText() {
    return RECORDS.stream().flatMap(r -> IntStream.range(0, r.getRecordComponents().length)
        .filter(i -> r.getRecordComponents()[i].getType() == String.class)
        .mapToObj(i -> dynamicTest(name(r, r.getRecordComponents()[i]) + " refuses an empty and a blank text", () -> {
          for (String blank : List.of("", " ", " \t\n")) {
            assertThrows(IllegalArgumentException.class, () -> SAMPLER.sampleRecordWith(r, i, blank), name(r, r.getRecordComponents()[i]) + " accepted '" + blank.replace("\n", "\\n") + "'");
          }
        })));
  }

  /** A link is a URI, which refuses what is not one, and an empty URI is one that names nothing: no record of the model holds either as a link. */
  @TestFactory
  Stream<DynamicTest> everyLinkComponentRefusesTheEmptyLink() {
    return RECORDS.stream().flatMap(r -> IntStream.range(0, r.getRecordComponents().length)
        .filter(i -> r.getRecordComponents()[i].getType() == URI.class || isOptionalOf(r.getRecordComponents()[i], URI.class))
        .mapToObj(i -> dynamicTest(name(r, r.getRecordComponents()[i]) + " refuses an empty link", () -> {
          Object empty = r.getRecordComponents()[i].getType() == URI.class ? URI.create("") : Optional.of(URI.create(""));
          assertThrows(IllegalArgumentException.class, () -> SAMPLER.sampleRecordWith(r, i, empty), name(r, r.getRecordComponents()[i]) + " accepted an empty link");
        })));
  }

  @Test
  void theLinkComponentsOfTheModelAreFoundAndNoOtherComponentHoldsALinkAsText() {
    Set<String> links = RECORDS.stream().flatMap(r -> Arrays.stream(r.getRecordComponents()).filter(c -> c.getType() == URI.class || isOptionalOf(c, URI.class)).map(c -> name(r, c))).collect(java.util.stream.Collectors.toSet());
    assertEquals(Set.of("domain.factual.EvidenceItem.source", "domain.factual.SourceRef.href", "domain.legal.Authority.url", "document.Datum.link"), links);
    for (Class<?> record : RECORDS) {
      for (RecordComponent c : record.getRecordComponents()) {
        boolean text = c.getType() == String.class || isOptionalOf(c, String.class);
        assertTrue(!text || !Set.of("source", "href", "url", "link").contains(c.getName()), name(record, c) + " holds a link as text, and a link is a URI");
      }
    }
  }

  private static boolean isOptionalOf(RecordComponent component, Class<?> type) {
    return component.getGenericType() instanceof ParameterizedType p && p.getRawType() == Optional.class && p.getActualTypeArguments()[0] == type;
  }

  @TestFactory
  Stream<DynamicTest> everyListAndSetComponentIsCopiedWhenTheRecordIsMadeAndCannotBeChangedAfterwards() {
    return RECORDS.stream().flatMap(r -> IntStream.range(0, r.getRecordComponents().length)
        .filter(i -> r.getRecordComponents()[i].getType() == List.class || r.getRecordComponents()[i].getType() == Set.class)
        .mapToObj(i -> dynamicTest(name(r, r.getRecordComponents()[i]) + " is copied", () -> {
          RecordComponent component = r.getRecordComponents()[i];
          Object element = SAMPLER.sample(((ParameterizedType) component.getGenericType()).getActualTypeArguments()[0]);
          Collection<Object> given = component.getType() == List.class ? new ArrayList<>(List.of(element)) : new HashSet<>(Set.of(element));
          Object record = SAMPLER.sampleRecordWith(r, i, given);
          given.clear();
          Collection<?> held = (Collection<?>) RecordSampler.read(record, component);
          assertEquals(1, held.size(), name(r, component) + " follows the collection it was given");
          assertThrows(UnsupportedOperationException.class, held::clear, name(r, component) + " can be changed through its accessor");
        })));
  }

  @Test
  void everySealedTypeOfTheModelIsAChoiceBetweenRecordsEnumsAndFurtherChoices() {
    List<Class<?>> sealed = MainClasses.in(ROOT + "shared", ROOT + "domain", ROOT + "document").stream().filter(Class::isSealed).toList();
    assertTrue(sealed.size() >= 12, "found " + sealed.size() + " sealed types");
    for (Class<?> s : sealed) {
      for (Class<?> alternative : s.getPermittedSubclasses()) {
        assertTrue(alternative.isRecord() || alternative.isEnum() || alternative.isSealed(),
            s.getSimpleName() + " permits " + alternative.getName() + ", which is neither a record nor an enum nor a sealed choice of its own");
      }
      assertTrue(Arrays.stream(s.getPermittedSubclasses()).count() >= 2, s.getSimpleName() + " is sealed over fewer than two alternatives: it is not a choice");
    }
    assertTrue(sealed.contains(io.github.metavacua.rule11.document.Numeral.class), "a numeral is a choice between a label and an item, and a span is a choice that has it among its alternatives");
  }
}
