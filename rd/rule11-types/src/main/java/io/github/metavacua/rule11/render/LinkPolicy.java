package io.github.metavacua.rule11.render;

import java.net.URI;

/**
 * How a link that the document carries becomes the reference that a file holds. A document records where a piece of evidence is as the data has it: a link from the root
 * of the repository, a URL, a content-addressed name. Where the file will be read from decides what a reader's program can resolve, so the choice is the caller's, and the
 * same for every format that writes links.
 */
@FunctionalInterface
public interface LinkPolicy {

  /** The links as the document has them, for a file that is read from the base of the data: nothing is changed. */
  LinkPolicy AS_GIVEN = link -> link;

  /** The reference for {@code link}, as the file holds it. It is never empty. */
  URI href(URI link);
}
