package io.github.metavacua.rule11.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** {@link Statement}: text that an author supplied, kept exactly, never empty, and always writable as XML. */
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
  @ValueSource(strings = {"", " ", "   ", "\t", "\n", " \r\n\t ", " ", "\u000B", "\u001C"})
  void aBlankTextIsRefused(String blank) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Statement.of(blank));
    assertTrue(e.getMessage().contains("blank"), e.getMessage());
  }

  @ParameterizedTest
  @ValueSource(strings = {"\u0000", "a\u0000b", "\u0001", "\u0008", "\u000B", "\u000C", "\u000E", "\u001F", "\uD800", "a\uDC00", "￾", "￿"})
  void aCharacterThatXmlForbidsIsRefusedWhereverItIs(String illegal) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Statement.of("The claim " + illegal + " is bad."));
    assertTrue(e.getMessage().contains("XML 1.0"), e.getMessage());
  }

  @ParameterizedTest
  @ValueSource(strings = {"\t", "a\nb", "a\rb", "a b", "é", "—", "퟿", "", "�", "😀", "𐀀"})
  void aCharacterThatXmlAllowsIsAccepted(String legal) {
    String text = "x" + legal + "y";
    assertEquals(text, Statement.of(text).text());
  }

  @Test
  void aStatementThatIsOnlyAnIllegalCharacterIsRefusedAsIllegalNotAsBlank() {
    // U+0001 is not white space, so the statement is not blank; it is refused for being illegal.
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Statement.of("\u0001"));
    assertTrue(e.getMessage().contains("U+0001"), e.getMessage());
  }

  @Test
  void aStatementAlreadyStatesWhatOtherStatesIfOthersTextWithoutItsFinalFullStopOccursInIt() {
    Statement contention = Statement.of("The fixture says that the report exists. It does.");
    assertTrue(contention.alreadyStates(Statement.of("that the report exists")));
    assertTrue(contention.alreadyStates(Statement.of("that the report exists.")), "a final full stop of the other text is left out");
    assertTrue(contention.alreadyStates(Statement.of("  that the report exists.  ")), "and so is white space around it");
    assertTrue(contention.alreadyStates(contention), "a statement states itself");
    assertTrue(contention.alreadyStates(Statement.of("It does.")));
  }

  @Test
  void aStatementDoesNotAlreadyStateWhatItDoesNotContain() {
    Statement contention = Statement.of("The fixture says that the report exists.");
    assertFalse(contention.alreadyStates(Statement.of("the fixture log")));
    assertFalse(contention.alreadyStates(Statement.of("THAT THE REPORT EXISTS")), "the comparison is case-sensitive");
    assertFalse(contention.alreadyStates(Statement.of("that the  report exists")), "and exact about white space inside");
    assertFalse(Statement.of("short").alreadyStates(Statement.of("a much longer statement than short")));
  }

  @Test
  void onlyOneFinalFullStopIsLeftOutOfTheOtherText() {
    // "It said so.." loses one stop and is compared as "It said so.", so it is stated where that is, and not where the text has no stop at all.
    assertTrue(Statement.of("It said so..").alreadyStates(Statement.of("It said so..")));
    assertTrue(Statement.of("It said so.").alreadyStates(Statement.of("It said so..")));
    assertFalse(Statement.of("It said so").alreadyStates(Statement.of("It said so..")));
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
