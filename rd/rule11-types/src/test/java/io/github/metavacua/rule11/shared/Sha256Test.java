package io.github.metavacua.rule11.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** {@link Sha256}: 64 lower-case hexadecimal digits, and the digest of a text encoded as UTF-8. The expected digests were computed with Python's hashlib. */
class Sha256Test {

  @ParameterizedTest
  @CsvSource(delimiter = '|', quoteCharacter = '\'', value = {
      "''                       | e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
      "'abc'                    | ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
      "'é'                 | 4a99557e4033c3539de2eb65472017cad5f9557f7a0625a09f1c3f6e2ba69c4c",
      "'Rule 11 — 😀' | 7bfca406890d22829c82448a05ed39f0ca79fdb8cff357fb16456e57a8f2aa6f"})
  void theDigestOfATextIsTheSha256OfItsUtf8Bytes(String text, String expected) {
    assertEquals(expected, Sha256.of(text == null ? "" : text).hex());
  }

  @Test
  void aLineBreakIsPartOfTheText() {
    assertEquals("7e18f737311b2dc3b2f269dd78396b0351f14fb66efa879f768cb23181883c78", Sha256.of("a\nb").hex());
    assertTrue(!Sha256.of("a\nb").equals(Sha256.of("a\r\nb")));
  }

  @Test
  void ofIsDeterministicAndEqualDigestsAreEqualValues() {
    assertEquals(Sha256.of("same"), Sha256.of(new String("same")));
    assertEquals(Sha256.of("same").hashCode(), Sha256.of("same").hashCode());
    assertTrue(!Sha256.of("one").equals(Sha256.of("two")));
  }

  @Test
  void aNullTextHasNoDigest() {
    assertThrows(NullPointerException.class, () -> Sha256.of(null));
  }

  @Test
  void aDigestIsExactlySixtyFourLowerCaseHexadecimalDigits() {
    String sixtyFour = "0123456789abcdef".repeat(4);
    assertEquals(sixtyFour, new Sha256(sixtyFour).hex());
    assertEquals(sixtyFour, new Sha256(sixtyFour).toString());
    assertEquals(64, Sha256.of("x").hex().length());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "", "0", "abc",
      "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcde",
      "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef0",
      "0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF",
      "0123456789abcdeg0123456789abcdef0123456789abcdef0123456789abcdef",
      " 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcde",
      "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\n"})
  void anythingElseIsRefused(String notADigest) {
    assertThrows(IllegalArgumentException.class, () -> new Sha256(notADigest));
  }

  @Test
  void aNullDigestIsRefused() {
    assertThrows(NullPointerException.class, () -> new Sha256(null));
  }

  @Test
  void theAbbreviationIsTheFirstEightDigits() {
    Sha256 digest = Sha256.of("abc");
    assertEquals("ba7816bf", digest.abbreviated());
    assertEquals(8, digest.abbreviated().length());
    assertTrue(digest.hex().startsWith(digest.abbreviated()));
  }
}
