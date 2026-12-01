package io.github.metavacua.rule11.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.metavacua.rule11.shared.Id;
import io.github.metavacua.rule11.shared.Statement;

/** The five kinds of span, and the clauses, headings and punctuation that are made of them. A document has no text that is not one of the five. */
class SpansTest {

  private static final Origin ORIGIN = new Origin("X1", "text");

  // ------------------------------------------------------------------------------------------------ Numeral

  @ParameterizedTest
  @ValueSource(strings = {"(a)", "(b)", "(b)(2)", "(1)", "(b)(4)", "(a)(1)(i)", "(c)(5)", "7.", "12.", "100."})
  void aNumeralIsASubdivisionLabelOrAnItemNumber(String text) {
    assertEquals(text, new Numeral(text).text());
    assertEquals(new Numeral(text), Numeral.label(text));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "a", "7", ".7", "7. ", " 7.", "(a", "a)", "()", "(a) ", " (a)", "(a).", "1.5.", "(a b)", "(\u00E9)", "-1.", "(a)(", "7.."})
  void anythingElseIsNotANumeral(String text) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new Numeral(text));
    assertTrue(e.getMessage().contains("numeral"), e.getMessage());
  }

  @Test
  void anItemNumberIsTheNumberAndAFullStopAndStartsAtOne() {
    assertEquals("1.", Numeral.item(1).text());
    assertEquals("7.", Numeral.item(7).text());
    assertEquals("2147483647.", Numeral.item(Integer.MAX_VALUE).text());
    for (int bad : new int[] {0, -1, Integer.MIN_VALUE}) assertThrows(IllegalArgumentException.class, () -> Numeral.item(bad));
    assertEquals(new Numeral("(b)(2)"), Numeral.label("(b)(2)"));
    assertThrows(NullPointerException.class, () -> new Numeral(null));
  }

  // ------------------------------------------------------------------------------------------------ Origin

  @Test
  void anOriginIsTheIdOfAnObjectAndThePathToAFieldOfIt() {
    Origin o = new Origin("rule11b2_para_2", "warrant[1]/argument");
    assertEquals("rule11b2_para_2", o.owner());
    assertEquals("warrant[1]/argument", o.path());
    assertEquals("rule11b2_para_2/warrant[1]/argument", o.toString());
  }

  @Test
  void anOriginCanBeMadeFromATypedIdByItsText() {
    assertEquals(new Origin("FX-L1", "text"), Origin.of(new io.github.metavacua.rule11.domain.legal.ContentionId("FX-L1"), "text"));
    assertEquals(new Origin("FX1", "title"), Origin.of(new io.github.metavacua.rule11.domain.paper.PaperId("FX1"), "title"));
  }

  @Test
  void anOriginsOwnerMustBeAnIdentifierAndItsPathMustNotBeBlank() {
    assertThrows(IllegalArgumentException.class, () -> new Origin("a b", "text"));
    assertThrows(IllegalArgumentException.class, () -> new Origin("", "text"));
    assertThrows(IllegalArgumentException.class, () -> new Origin("X1", ""));
    assertThrows(IllegalArgumentException.class, () -> new Origin("X1", "  "));
    assertThrows(NullPointerException.class, () -> new Origin(null, "text"));
    assertThrows(NullPointerException.class, () -> new Origin("X1", null));
    assertThrows(NullPointerException.class, () -> Origin.of(null, "text"), "a null owner is not the owner called null");
    assertThrows(IllegalArgumentException.class, () -> Origin.of(new io.github.metavacua.rule11.domain.paper.PaperId("FX1"), " "));
  }

  @Test
  void everyIdentityOfTheModelIsAnIdThatAnOriginCanBeMadeFrom() {
    List<Id> ids = List.of(new io.github.metavacua.rule11.domain.paper.PaperId("P"), new io.github.metavacua.rule11.domain.legal.ContentionId("C"),
        new io.github.metavacua.rule11.domain.factual.FactId("F"), new io.github.metavacua.rule11.domain.denial.DenialId("D"),
        new io.github.metavacua.rule11.domain.factual.EvidenceId("E"), new io.github.metavacua.rule11.domain.legal.AuthorityId("A"));
    for (Id id : ids) assertEquals(new Origin(id.value(), "text"), Origin.of(id, "text"), id.getClass().getSimpleName());
  }

  // ------------------------------------------------------------------------------------------------ Datum and Content

  @Test
  void aDatumIsAFormattedValueWithItsOriginAndMayLinkToWhatItNames() {
    Datum plain = Datum.of("A citation", ORIGIN);
    assertEquals("A citation", plain.text());
    assertEquals(ORIGIN, plain.origin());
    assertEquals(Optional.empty(), plain.link());
    Datum linked = Datum.linked("A citation", ORIGIN, "https://example.invalid/x");
    assertEquals(Optional.of("https://example.invalid/x"), linked.link());
    assertNotEquals(plain, linked);
    assertEquals(plain, new Datum("A citation", ORIGIN, Optional.empty()));
  }

  @Test
  void aDatumsTextIsNotBlankAndIsKeptWhateverItHolds() {
    assertThrows(IllegalArgumentException.class, () -> Datum.of("", ORIGIN));
    assertThrows(IllegalArgumentException.class, () -> Datum.of("   ", ORIGIN));
    assertEquals("a\u0001b", Datum.of("a\u0001b", ORIGIN).text(), "whether a format can write a control character is for the format");
    assertEquals("a\uD800b", Datum.of("a\uD800b", ORIGIN).text());
    assertThrows(NullPointerException.class, () -> Datum.of(null, ORIGIN));
    assertThrows(NullPointerException.class, () -> Datum.of("x", null));
    assertThrows(NullPointerException.class, () -> new Datum("x", ORIGIN, null));
    assertThrows(IllegalArgumentException.class, () -> Datum.linked("x", ORIGIN, ""), "a link that says nothing links to nothing");
    assertThrows(IllegalArgumentException.class, () -> Datum.linked("x", ORIGIN, "   "));
    assertThrows(IllegalArgumentException.class, () -> new Datum("x", ORIGIN, Optional.of("\u00a0")));
    assertEquals("23 November 2026", Datum.ofDate(java.time.LocalDate.of(2026, 11, 23), ORIGIN).text(), "a date is written as the day, the month in words, and the year");
    assertEquals("a\tb \u2014 \uD83D\uDE00", Datum.of("a\tb \u2014 \uD83D\uDE00", ORIGIN).text());
  }

  @Test
  void contentIsTheAuthorsTextUnchangedWithItsOrigin() {
    Statement text = Statement.of("  An argument,\twith odd  spacing.  ");
    Content c = new Content(text, ORIGIN);
    assertEquals("  An argument,\twith odd  spacing.  ", c.text());
    assertEquals(text, c.statement());
    assertEquals(ORIGIN, c.origin());
    assertThrows(NullPointerException.class, () -> new Content(null, ORIGIN));
    assertThrows(NullPointerException.class, () -> new Content(text, null));
  }

  // ------------------------------------------------------------------------------------------------ Punctuation and RuleSpan

  @Test
  void punctuationIsAClosedSetOfTenAndEachSpanSaysExactlyWhatItShows() {
    assertEquals(List.of(" ", ".", ":", ": ", ", ", "; ", " (", ").", " \u2014", "\u2014"), Arrays.stream(Punctuation.values()).map(Punctuation::text).toList());
    assertEquals(List.of("SPACE", "STOP", "COLON", "COLON_SPACE", "COMMA_SPACE", "SEMICOLON_SPACE", "SPACE_OPEN", "CLOSE_STOP", "SPACE_DASH", "EM_DASH"),
        Arrays.stream(Punctuation.values()).map(Enum::name).toList());
  }

  @ParameterizedTest
  @EnumSource(Punctuation.class)
  void aPunctuationSpanCarriesNoWords(Punctuation p) {
    assertTrue(p.text().chars().noneMatch(Character::isLetterOrDigit), "'" + p.text() + "' has a letter or a digit");
    assertFalse(p.text().isEmpty());
  }

  @TestFactory
  Stream<DynamicTest> aRuleSpanSaysTheRulesWordsAsTheyStandInTheSentenceOrCapitalisedAsALabel() {
    return Arrays.stream(RuleWords.values()).map(w -> dynamicTest(w.name(), () -> {
      assertEquals(w.fragment(), RuleSpan.inline(w).text());
      assertEquals(w.capitalised(), RuleSpan.capitalised(w).text());
      assertEquals(new RuleSpan(w, false), RuleSpan.inline(w));
      assertEquals(new RuleSpan(w, true), RuleSpan.capitalised(w));
      assertNotEquals(RuleSpan.inline(w), RuleSpan.capitalised(w));
    }));
  }

  @Test
  void aRuleSpanNeedsWords() {
    assertThrows(NullPointerException.class, () -> new RuleSpan(null, true));
  }

  @Test
  void aSpanIsOneOfFiveKindsAndThereIsNoSixth() {
    assertEquals(Set.of(RuleSpan.class, Content.class, Datum.class, Numeral.class, Punctuation.class), Set.of(Span.class.getPermittedSubclasses()));
    List<String> kinds = Stream.<Span>of(RuleSpan.inline(RuleWords.PLEADING), new Content(Statement.of("x"), ORIGIN), Datum.of("y", ORIGIN), Numeral.item(1), Punctuation.STOP).map(s -> switch (s) {
      case RuleSpan r -> "rule";
      case Content c -> "content";
      case Datum d -> "datum";
      case Numeral n -> "numeral";
      case Punctuation p -> "punctuation";
    }).toList();
    assertEquals(List.of("rule", "content", "datum", "numeral", "punctuation"), kinds);
  }

  // ------------------------------------------------------------------------------------------------ Clause

  @Test
  void aClauseIsTheTextOfItsSpansInOrder() {
    Clause c = Clause.of(RuleSpan.capitalised(RuleWords.WARRANTED_BY), Punctuation.COLON, Punctuation.SPACE, Datum.of("A citation", ORIGIN), Punctuation.STOP);
    assertEquals("Warranted by: A citation.", c.text());
    assertEquals(5, c.spans().size());
    assertEquals("Signed", Clause.of(RuleSpan.capitalised(RuleWords.SIGNED)).text());
    assertEquals(new Clause(List.of(Punctuation.STOP)), Clause.of(Punctuation.STOP));
    assertThrows(NullPointerException.class, () -> new Clause(null));
  }

  // ------------------------------------------------------------------------------------------------ Clauses

  @Test
  void aLabelIsTheRulesWordsCapitalisedAndAColon() {
    Clause label = Clauses.label(RuleWords.WARRANTED_BY);
    assertEquals("Warranted by:", label.text());
    assertEquals(List.of(RuleSpan.capitalised(RuleWords.WARRANTED_BY), Punctuation.COLON), label.spans());
  }

  @Test
  void aValueIsASpaceThenItsSpans() {
    assertEquals(" a citation", Clauses.value(Datum.of("a citation", ORIGIN)).text());
    assertEquals(" a; b.", Clauses.value(Datum.of("a", ORIGIN), Punctuation.SEMICOLON_SPACE, Datum.of("b", ORIGIN), Punctuation.STOP).text());
    assertEquals(" a", Clauses.value(List.of(Datum.of("a", ORIGIN))).text());
    assertEquals(" ", Clauses.value(List.of()).text(), "no value is just the space");
    assertEquals(Punctuation.SPACE, Clauses.value(Datum.of("a", ORIGIN)).spans().getFirst());
  }

  @Test
  void aListIsItsItemsSeparatedBySemicolonsAndEndedByAFullStop() {
    Datum a = Datum.of("A", ORIGIN);
    Datum b = Datum.of("B", ORIGIN);
    Datum c = Datum.of("C", ORIGIN);
    assertEquals(List.of(a, Punctuation.STOP), Clauses.semicolonList(List.of(a)));
    assertEquals(List.of(a, Punctuation.SEMICOLON_SPACE, b, Punctuation.STOP), Clauses.semicolonList(List.of(a, b)));
    assertEquals(List.of(a, Punctuation.SEMICOLON_SPACE, b, Punctuation.SEMICOLON_SPACE, c, Punctuation.STOP), Clauses.semicolonList(List.of(a, b, c)));
    assertEquals(List.of(Punctuation.STOP), Clauses.semicolonList(List.<Span>of()));
  }

  @TestFactory
  Stream<DynamicTest> aFullStopIsAddedUnlessTheTextAlreadyEndsASentence() {
    record Case(String text, boolean stop) { }
    return Stream.of(
        new Case("A text", true), new Case("A text.", false), new Case("A text!", false), new Case("A text?", false),
        new Case("A text. ", false), new Case("A text.\n", false), new Case("A text.  \t", false),
        new Case("A text (a note)", true), new Case("A text (a note.)", true), new Case("A text.)", true), new Case("A text,", true), new Case("A text:", true),
        new Case("First. Second", true), new Case("First.\nSecond", true), new Case("e.g.", false), new Case(".", false))
        .map(c -> dynamicTest("'" + c.text().replace("\n", "\\n").replace("\t", "\\t") + "'", () ->
            assertEquals(c.stop() ? List.of(Punctuation.STOP) : List.of(), Clauses.stopUnlessEnded(c.text()))));
  }

  // ------------------------------------------------------------------------------------------------ Heading

  @Test
  void aHeadingIsTheTextOfItsSpansAndMayStartWithANumeral() {
    Heading numbered = Heading.of(Numeral.item(3), Punctuation.SPACE, Datum.of("A title", ORIGIN));
    assertEquals("3. A title", numbered.text());
    assertEquals(Optional.of(Numeral.item(3)), numbered.numeral());
    Heading plain = Heading.of(Datum.of("A title", ORIGIN), Punctuation.STOP);
    assertEquals(Optional.empty(), plain.numeral());
    assertEquals(Optional.empty(), Heading.of(RuleWords.SPECIFICALLY_SO_IDENTIFIED).numeral());
  }

  @Test
  void aHeadingInTheRulesWordsIsTheWordsCapitalisedAndALabelledOneHasTheLabelFirst() {
    assertEquals("Evidentiary support", Heading.of(RuleWords.EVIDENTIARY_SUPPORT).text());
    assertEquals("(b)(2) Claims, defenses, and other legal contentions", Heading.labelled("(b)(2)", RuleWords.LEGAL_CONTENTIONS).text());
    assertEquals(Optional.of(new Numeral("(b)(2)")), Heading.labelled("(b)(2)", RuleWords.LEGAL_CONTENTIONS).numeral());
    assertThrows(IllegalArgumentException.class, () -> Heading.labelled("b2", RuleWords.LEGAL_CONTENTIONS));
    assertThrows(NullPointerException.class, () -> new Heading(null));
  }

  // ------------------------------------------------------------------------------------------------ Level

  @Test
  void theLevelsRunFromTheDocumentDownToTheParagraph() {
    assertEquals(List.of(Level.DOCUMENT, Level.PART, Level.SECTION, Level.SUBSECTION, Level.PARAGRAPH), List.of(Level.values()));
  }
}
