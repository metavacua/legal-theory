package io.github.metavacua.rule11.shared;

import java.util.Objects;
import java.util.regex.Pattern;

/** The checks that the value types of the model share: an identifier looks like one, a name is not blank, and an item is numbered from one. */
public final class Checks {

  private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

  private Checks() { }

  /** Returns {@code value} if it is a valid identifier (letters, digits, '.', '_' and '-', starting with a letter or digit), and throws otherwise. */
  public static String identifier(String value, String what) {
    Objects.requireNonNull(value, what);
    if (!IDENTIFIER.matcher(value).matches()) throw new IllegalArgumentException(what + " is letters, digits, '.', '_' and '-', starting with a letter or digit: '" + value + "'");
    return value;
  }

  /** Returns {@code number} if it can number an item, which is to say that it is one or more, and throws otherwise: items are numbered from 1. */
  public static int itemNumber(int number, String what) {
    if (number < 1) throw new IllegalArgumentException(what + " is numbered from 1: " + number);
    return number;
  }

  /**
   * Returns {@code value} if it has a visible character, and throws otherwise. A character is not visible if it is white space ({@link Character#isWhitespace})
   * or a space separator ({@link Character#isSpaceChar}), which is what {@link String#isBlank} leaves out: the no-break spaces U+00A0, U+2007 and U+202F.
   */
  public static String nonBlank(String value, String what) {
    Objects.requireNonNull(value, what);
    if (value.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))) throw new IllegalArgumentException(what + " must not be blank");
    return value;
  }
}
