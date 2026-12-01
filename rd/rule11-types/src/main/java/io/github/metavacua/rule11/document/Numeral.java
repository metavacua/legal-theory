package io.github.metavacua.rule11.document;

import java.util.Objects;
import java.util.regex.Pattern;

import io.github.metavacua.rule11.shared.Checks;

/** A subdivision label such as {@code (b)(2)}, or an item number such as {@code 7.}. */
public record Numeral(String text) implements Span {

  private static final Pattern FORM = Pattern.compile("(\\([a-z0-9]+\\))+|\\d+\\.");

  public Numeral {
    Objects.requireNonNull(text, "text");
    if (!FORM.matcher(text).matches()) throw new IllegalArgumentException("a numeral is a subdivision label or an item number: '" + text + "'");
  }

  /** The label of a subdivision, such as {@code (a)} or {@code (b)(2)}. */
  public static Numeral label(String text) { return new Numeral(text); }

  /** The number of an item: {@code 7.}. */
  public static Numeral item(int number) {
    return new Numeral(Checks.itemNumber(number, "an item") + ".");
  }
}
