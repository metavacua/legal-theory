package io.github.metavacua.rule11.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** {@link XmlChars}: the characters that XML 1.0 allows (production Char), at and around every boundary of the production. */
class XmlCharsTest {

  /** The code points just inside each range of {@code #x9 | #xA | #xD | [#x20-#xD7FF] | [#xE000-#xFFFD] | [#x10000-#x10FFFF]}. */
  @ParameterizedTest
  @ValueSource(ints = {0x9, 0xA, 0xD, 0x20, 0x7E, 0x7F, 0x85, 0xA0, 0xD7FF, 0xE000, 0xFFFD, 0x10000, 0x1F600, 0x10FFFF})
  void aCodePointInsideARangeIsLegal(int codePoint) {
    String text = "a" + new String(Character.toChars(codePoint)) + "b";
    assertSame(text, XmlChars.requireLegal(text));
  }

  /** The code points just outside each range, and the controls between them. */
  @ParameterizedTest
  @ValueSource(ints = {0x0, 0x1, 0x8, 0xB, 0xC, 0xE, 0x1F, 0xFFFE, 0xFFFF})
  void aCodePointOutsideEveryRangeIsRefusedWithItsCodeAndIndex(int codePoint) {
    String text = "ab" + new String(Character.toChars(codePoint)) + "c";
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal(text));
    assertTrue(e.getMessage().contains(String.format("U+%04X", codePoint)), e.getMessage());
    assertTrue(e.getMessage().contains("index 2"), e.getMessage());
  }

  @Test
  void aLoneSurrogateIsRefusedAndAPairIsLegal() {
    assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal("\uD800"));
    assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal("\uDBFF"));
    assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal("\uDC00"));
    assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal("\uDFFF"));
    assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal("a\uD83D"), "a high surrogate at the end has no low surrogate");
    assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal("\uDE00\uD83D"), "a low surrogate then a high one is not a pair");
    assertEquals("😀", XmlChars.requireLegal("😀"));
  }

  @Test
  void theIndexOfAnIllegalCharacterIsCountedInCharsEvenAfterASupplementaryCharacter() {
    String text = "😀\u0001";
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal(text));
    assertTrue(e.getMessage().contains("index 2"), e.getMessage());
  }

  @Test
  void theEmptyTextIsLegalAndTheFirstIllegalCharacterIsTheOneReported() {
    assertEquals("", XmlChars.requireLegal(""));
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> XmlChars.requireLegal("\u0001 then \u0002"));
    assertTrue(e.getMessage().contains("U+0001"), e.getMessage());
  }

  @Test
  void aNullTextIsRefused() {
    assertThrows(NullPointerException.class, () -> XmlChars.requireLegal(null));
  }
}
