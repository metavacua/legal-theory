package io.github.metavacua.rule11.render.akn;

import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.render.LinkPolicy;

/**
 * What a rendering of a document as Akoma Ntoso needs besides the document and its metadata.
 *
 * @param proponent the element of the metadata that the document's proponent is, written as the {@code refersTo} of the proponent in the preface, such as
 *                  {@code #mclean}; empty if the metadata describes no such person
 * @param links     how a link in the document becomes the href of a {@code ref}, and the relative href that the carried metadata has
 */
public record AknOptions(Optional<MetaReference> proponent, LinkPolicy links) {

  public AknOptions {
    Objects.requireNonNull(proponent, "proponent");
    Objects.requireNonNull(links, "links");
  }

  /** Options for a document whose proponent the metadata does not describe. */
  public AknOptions(LinkPolicy links) { this(Optional.empty(), links); }

  /** The same options, with the proponent that the metadata describes. */
  public AknOptions withProponent(MetaReference reference) { return new AknOptions(Optional.of(reference), links); }
}
