package io.github.metavacua.rule11.domain.paper;

import java.util.Objects;

/**
 * The text of one contention of a paper names another contention of the same paper, by its number: legal contention 6 says "the warrants of contentions 1 to 5", and legal
 * contention 2 says "for the reasons in contention 1". The preparer types what an author's prose names, and the model holds it as data. It decides what a selection of the
 * paper contains (a selection that kept the first and not the second would name a contention that its paper does not have) and asserts nothing in a document. A contention
 * does not name itself.
 *
 * @param from the contention whose text names the other
 * @param to   the contention that it names
 */
public record Reference(ContentionRef from, ContentionRef to) {

  public Reference {
    Objects.requireNonNull(from, "from");
    Objects.requireNonNull(to, "to");
    if (from.equals(to)) throw new IllegalArgumentException("a contention does not name itself: " + from.id());
  }
}
