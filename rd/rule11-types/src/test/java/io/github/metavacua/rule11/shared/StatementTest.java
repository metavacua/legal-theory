package io.github.metavacua.rule11.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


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

  @Test
  void aStatementThatIsOnlyAControlCharacterIsNotBlankAndIsKept() {
    // U+0001 is not white space, so the statement is not blank.
    assertEquals("\u0001", Statement.of("\u0001").text());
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
