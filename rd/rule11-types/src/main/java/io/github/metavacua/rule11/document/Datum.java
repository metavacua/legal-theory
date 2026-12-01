package io.github.metavacua.rule11.document;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.shared.Checks;

/** A value formatted from a typed object: a date, a citation, an item of evidence, a name. It may link to the thing it names, by a {@link URI} that is never empty. */
public record Datum(String text, Origin origin, Optional<URI> link) implements Span {

  private static final DateTimeFormatter DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH);

  public Datum {
    Checks.nonBlank(text, "the text of a datum");
    Objects.requireNonNull(origin, "origin");
    Objects.requireNonNull(link, "link");
    link.ifPresent(l -> Checks.link(l, "the link of a datum"));
  }

  public static Datum of(String text, Origin origin) { return new Datum(text, origin, Optional.empty()); }

  public static Datum linked(String text, Origin origin, URI link) { return new Datum(text, origin, Optional.of(link)); }

  /** A date, written as the paper writes one: the day, the month in words, and the year, as {@code 23 November 2026}. */
  public static Datum ofDate(LocalDate date, Origin origin) { return of(DAY_MONTH_YEAR.format(date), origin); }
}
