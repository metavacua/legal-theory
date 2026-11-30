package io.github.metavacua.rule11.shared;

import java.util.Objects;
import java.util.regex.Pattern;

/** The two checks that the value types of the model share: an identifier looks like one, and a name is not blank. */
public final class Checks {

  private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

  private Checks() { }

  /** Returns {@code value} if it is a valid identifier (letters, digits, '.', '_' and '-', starting with a letter or digit), and throws otherwise. */
  public static String identifier(String value, String what) {
    Objects.requireNonNull(value, what);
    if (!IDENTIFIER.matcher(value).matches()) throw new IllegalArgumentException(what + " is letters, digits, '.', '_' and '-', starting with a letter or digit: '" + value + "'");
    return value;
  }

  /** Returns {@code value} if it has a visible character, and throws otherwise. */
  public static String nonBlank(String value, String what) {
    Objects.requireNonNull(value, what);
    if (value.isBlank()) throw new IllegalArgumentException(what + " must not be blank");
    return value;
  }
}
