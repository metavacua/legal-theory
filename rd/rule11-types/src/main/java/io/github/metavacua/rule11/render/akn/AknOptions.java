package io.github.metavacua.rule11.render.akn;

import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.render.LinkPolicy;

/**
 * What a rendering of a document as Akoma Ntoso needs besides the document and its metadata.
 *
 * @param proponent     the element of the metadata that the document's proponent is, written as the {@code refersTo} of the proponent in the preface, such as
 *                      {@code #mclean}; empty if the metadata describes no such person
 * @param links         how a link in the document becomes the href of a {@code ref}: the links of the data are all from one base, the root of the repository, and the policy makes each
 *                      relative to the file that is written
 * @param metadataLinks how a relative href of the metadata that is carried becomes the href that the file holds. Those are relative to the directory of the file that the metadata
 *                      was read from, which is not the base of the links of the data, so this policy has that directory for its base
 */
public record AknOptions(Optional<MetaReference> proponent, LinkPolicy links, LinkPolicy metadataLinks) {

  public AknOptions {
    Objects.requireNonNull(proponent, "proponent");
    Objects.requireNonNull(links, "links");
    Objects.requireNonNull(metadataLinks, "metadataLinks");
  }

  /** Options for a document whose proponent the metadata does not describe, and whose metadata has the same base as the links of the data. */
  public AknOptions(LinkPolicy links) { this(Optional.empty(), links, links); }

  /** The same options, with the proponent that the metadata describes. */
  public AknOptions withProponent(MetaReference reference) { return new AknOptions(Optional.of(reference), links, metadataLinks); }
}
