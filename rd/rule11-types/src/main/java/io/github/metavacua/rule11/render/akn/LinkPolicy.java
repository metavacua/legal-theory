package io.github.metavacua.rule11.render.akn;

/**
 * How a link that the document carries becomes the {@code href} of an Akoma Ntoso {@code ref}. A document records where a piece of evidence is as its author
 * gave it (a path within the repository, a URL, a content-addressed name); where the Akoma Ntoso file will be read from decides what a reader's program
 * can resolve, so the choice is the caller's.
 */
@FunctionalInterface
public interface LinkPolicy {

  /** The href for {@code link}. It is never blank. */
  String href(String link);
}
