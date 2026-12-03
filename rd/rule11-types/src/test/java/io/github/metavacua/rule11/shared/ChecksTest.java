package io.github.metavacua.rule11.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** {@link Checks}: the two checks that the value types share. */
class ChecksTest {

  @ParameterizedTest
  @ValueSource(strings = {"A", "a", "0", "9z", "X1", "FX-L1", "rule11b2_para_2", "a.b-c_d", "A1.2", "AU-FX1", "0abc", "Z--", "a.", "a_"})
  void anIdentifierStartsWithALetterOrADigitAndContinuesWithLettersDigitsDotUnderscoreAndHyphen(String id) {
    assertSame(id, Checks.identifier(id, "an id"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "-a", ".a", "_a", "a b", " a", "a ", "a/b", "a\\b", "a:b", "a,b", "a\nb", "a\n", "é", "aé", "١", "(a)", "a#", "a?"})
  void anythingElseIsNotAnIdentifier(String notAnId) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Checks.identifier(notAnId, "a thing id"));
    assertTrue(e.getMessage().startsWith("a thing id is"), "the message says what is wrong with what: " + e.getMessage());
  }

  @Test
  void aNullIdentifierIsRefusedAsNullAndTheMessageNamesIt() {
    NullPointerException e = assertThrows(NullPointerException.class, () -> Checks.identifier(null, "a thing id"));
    assertEquals("a thing id", e.getMessage());
  }

  @ParameterizedTest
  @ValueSource(strings = {"a", " a ", "two words", ".", "é", "  x\n"})
  void aNameWithAVisibleCharacterIsNotBlank(String name) {
    assertSame(name, Checks.nonBlank(name, "a name"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "   ", "\t", "\n", " \r\n\t ", "\u000B", "\u001C", "\u00A0", "\u2007", "\u202F", " \u00A0 ", "\u00A0\u00A0", "\u2003", "\u3000", "\u2028"})
  void aNameWithoutAVisibleCharacterIsBlank(String blank) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Checks.nonBlank(blank, "a name"));
    assertEquals("a name must not be blank", e.getMessage());
  }

  @Test
  void aNullNameIsRefusedAsNullAndTheMessageNamesIt() {
    NullPointerException e = assertThrows(NullPointerException.class, () -> Checks.nonBlank(null, "a name"));
    assertEquals("a name", e.getMessage());
  }
}
