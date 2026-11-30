package io.github.metavacua.rule11.document;

import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.shared.Checks;
import io.github.metavacua.rule11.shared.XmlChars;

/** A value formatted from a typed object: a date, a citation, an item of evidence, a name. It may link to the thing it names. */
public record Datum(String text, Origin origin, Optional<String> link) implements Span {

  public Datum {
    Checks.nonBlank(text, "the text of a datum");
    XmlChars.requireLegal(text);
    Objects.requireNonNull(origin, "origin");
    Objects.requireNonNull(link, "link");
  }

  public static Datum of(String text, Origin origin) { return new Datum(text, origin, Optional.empty()); }

  public static Datum linked(String text, Origin origin, String link) { return new Datum(text, origin, Optional.of(link)); }
}
