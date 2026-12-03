package io.github.metavacua.rule11.document;

import java.util.Objects;
import java.util.regex.Pattern;

import io.github.metavacua.rule11.shared.Checks;

/**
 * The numeral that begins a heading: one of two things, and the type says which. A {@link Label} is what the rule calls a subdivision ({@code (a)}, {@code (b)(2)});
 * an {@link Item} is the number of an item in a list ({@code 7.}). A renderer that needs to know which it has asks the type, and reads the number of an item as a number.
 */
public sealed interface Numeral extends Span permits Numeral.Label, Numeral.Item {

  /** The rule's own label of a subdivision: one or more designators in parentheses, such as {@code (a)}, {@code (b)} or {@code (b)(1)}. */
  record Label(String text) implements Numeral {

    private static final Pattern FORM = Pattern.compile("(\\([a-z0-9]+\\))+");

    public Label {
      Objects.requireNonNull(text, "text");
      if (!FORM.matcher(text).matches()) throw new IllegalArgumentException("a numeral is a subdivision label such as (b)(2) or an item number such as 7.: '" + text + "'");
    }

    /** The last designator of the label, without its parentheses: {@code 2} of {@code (b)(2)}, {@code a} of {@code (a)}. */
    public String designator() { return text.substring(text.lastIndexOf('(') + 1, text.length() - 1); }
  }

  /** The number of an item, from 1, written as the number and a full stop: {@code 7.}. */
  record Item(int number) implements Numeral {

    public Item {
      Checks.itemNumber(number, "an item");
    }

    @Override public String text() { return number + "."; }
  }
}
