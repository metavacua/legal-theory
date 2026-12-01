package io.github.metavacua.rule11.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** {@link Statement}: text that an author supplied, kept exactly, never blank. Whether a format can write it is for the format: see XmlCharactersTest. */
class StatementTest {

  @Test
  void aStatementKeepsItsTextExactlyIncludingTheWhiteSpaceAroundIt() {
    String text = "  A claim.\n\tWith two lines, and  double spaces.  ";
    Statement s = Statement.of(text);
    assertEquals(text, s.text());
    assertEquals(text, s.toString());
    assertEquals(new Statement(text), s);
  }

  @Test
  void ofAndTheConstructorAgree() {
    assertEquals(new Statement("x"), Statement.of("x"));
    assertEquals(new Statement("x").hashCode(), Statement.of("x").hashCode());
  }

  @Test
  void aNullTextIsRefused() {
    assertThrows(NullPointerException.class, () -> Statement.of(null));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "   ", "\t", "\n", " \r\n\t ", "\u000B", "\u001C", "\u00A0", "\u2007", "\u202F", " \u00A0 ", "\u00A0\u00A0", "\u2003", "\u3000", "\u2028"})
  void aBlankTextIsRefused(String blank) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Statement.of(blank));
    assertTrue(e.getMessage().contains("blank"), e.getMessage());
  }

  /** Text is text: the model keeps a character that XML 1.0 forbids as it keeps any other, and the XML formats refuse it when they write (see XmlCharactersTest). */
  @ParameterizedTest
  @ValueSource(strings = {"\u0000", "a\u0000b", "\u0001", "\u0008", "\u000B", "\u000C", "\u000E", "\u001F", "\uD800", "a\uDC00", "\uFFFE", "\uFFFF",
      "\t", "a\nb", "a\rb", "a\r\nb", "a\u00A0b", "\u00E9", "\u2014", "\uD7FF", "\uE000", "\uFFFD", "\uD83D\uDE00", "\uD800\uDC00"})
  void aStatementKeepsAnyCharacterWhereverItIsIncludingOnesThatXmlForbids(String character) {
    String text = "The claim " + character + " is made.";
    assertEquals(text, Statement.of(text).text());
  }

  /** What is left of a statement that is only a full stop is nothing, and nothing has said nothing: it is not the same sentence as any text, not even as itself. */
  @ParameterizedTest
  @ValueSource(strings = {".", " . ", "\u00A0."})
  void aStatementThatIsOnlyAFullStopIsNotTheSameSentenceAsAnyStatementNotEvenItself(String onlyAStop) {
    assertFalse(Statement.of("anything at all").sameSentenceAs(Statement.of(onlyAStop)));
    assertFalse(Statement.of(onlyAStop).sameSentenceAs(Statement.of("anything at all")));
    assertFalse(Statement.of("A statement that ends with a full stop.").sameSentenceAs(Statement.of(onlyAStop)));
    assertFalse(Statement.of(onlyAStop).sameSentenceAs(Statement.of(onlyAStop)));
    assertFalse(Statement.of(".").sameSentenceAs(Statement.of("..")));
  }

  @Test
  void aStatementThatIsOnlyAControlCharacterIsNotBlankAndIsKept() {
    // U+0001 is not white space, so the statement is not blank.
    assertEquals("\u0001", Statement.of("\u0001").text());
  }

  @Test
  void twoStatementsAreTheSameSentenceIfTheyAreTheSameTextOnceWhiteSpaceAndOneFinalFullStopAreNormalised() {
    Statement sentence = Statement.of("The fixture says that the report exists.");
    assertTrue(sentence.sameSentenceAs(sentence), "a statement is the same sentence as itself");
    assertTrue(sentence.sameSentenceAs(Statement.of("The fixture says that the report exists")), "a final full stop that the other text lacks is left out");
    assertTrue(Statement.of("The fixture says that the report exists").sameSentenceAs(sentence), "and the other way round");
    assertTrue(sentence.sameSentenceAs(Statement.of("  The fixture says that the report exists.  ")), "white space at either end is left out");
    assertTrue(sentence.sameSentenceAs(Statement.of("The fixture  says\nthat\tthe report\u00A0exists . ")), "a run of white space of any kind is one space, and a full stop after a space is the final full stop");
    assertTrue(Statement.of("It said so..").sameSentenceAs(Statement.of("It said so..")));
  }

  @Test
  void aPartOfASentenceIsNotTheSentenceAndASentenceThatCarriesAnotherIsNotTheOther() {
    Statement contention = Statement.of("The fixture says that the report exists. It does.");
    assertFalse(contention.sameSentenceAs(Statement.of("that the report exists")), "a part of the text is not the text");
    assertFalse(contention.sameSentenceAs(Statement.of("It does.")), "nor is the last of its two sentences");
    assertFalse(Statement.of("that the report exists").sameSentenceAs(contention), "and the whole is not the part");
    // the finding that a substring test is a mistake: Section 2 is not Section 2.1
    assertFalse(Statement.of("Section 2.1 of the terms applies.").sameSentenceAs(Statement.of("Section 2")));
    assertFalse(Statement.of("Section 2.1 of the terms").sameSentenceAs(Statement.of("Section 2")));
    assertFalse(Statement.of("Per Section 2.1 of the terms, the clause applies.").sameSentenceAs(Statement.of("Section 2")));
  }

  @Test
  void theComparisonIsExactBesidesTheWhiteSpaceAndTheFinalFullStop() {
    Statement contention = Statement.of("The fixture says that the report exists.");
    assertFalse(contention.sameSentenceAs(Statement.of("THE FIXTURE SAYS THAT THE REPORT EXISTS")), "the comparison is case-sensitive");
    assertFalse(contention.sameSentenceAs(Statement.of("The fixture says that the report exist")), "and exact about every letter");
    assertFalse(contention.sameSentenceAs(Statement.of("The fixture, says that the report exists")), "and about a comma");
    assertFalse(contention.sameSentenceAs(Statement.of("The fixture says that the report exists?")), "and about another end of a sentence");
    assertFalse(Statement.of("short").sameSentenceAs(Statement.of("a much longer statement than short")));
  }

  @Test
  void onlyOneFinalFullStopIsLeftOut() {
    // "It said so.." loses one stop and is compared as "It said so.": the same as itself, and not the same as "It said so." (which is "It said so") or "It said so"
    assertTrue(Statement.of("It said so..").sameSentenceAs(Statement.of("It said so.. ")));
    assertFalse(Statement.of("It said so.").sameSentenceAs(Statement.of("It said so..")));
    assertFalse(Statement.of("It said so").sameSentenceAs(Statement.of("It said so..")));
  }

  @Test
  void theSameSentenceIsTheSameSentenceFromEitherSide() {
    List<String> texts = List.of("A claim.", "A claim", " A  claim .", "Another claim.", "It said so..", "It said so.", ".", "Section 2", "Section 2.1 of the terms.");
    for (String a : texts)
      for (String b : texts)
        assertEquals(Statement.of(a).sameSentenceAs(Statement.of(b)), Statement.of(b).sameSentenceAs(Statement.of(a)), "'" + a + "' and '" + b + "'");
  }

  @Test
  void aStatementIsAValueAndNotAnIdentity() {
    Statement a = Statement.of("same");
    Statement b = Statement.of(new String("same"));
    assertEquals(a, b);
    assertFalse(a == b);
    assertSame(a, a);
  }
}
