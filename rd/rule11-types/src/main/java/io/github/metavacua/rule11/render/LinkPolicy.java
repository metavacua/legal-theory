package io.github.metavacua.rule11.render;

/**
 * How a link that the document carries becomes the reference that a file holds. A document records where a piece of evidence is as its author gave it (a path
 * within the repository, a URL, a content-addressed name); where the file will be read from decides what a reader's program can resolve, so the choice is the
 * caller's, and the same for every format that writes links.
 */
@FunctionalInterface
public interface LinkPolicy {

  /** The links as the document has them, for a file that is read from the base of the data: nothing is changed. */
  LinkPolicy AS_GIVEN = link -> link;

  /** The reference for {@code link}, as the file holds it. It is never blank. */
  String href(String link);
}
