package io.github.metavacua.rule11.render.akn;

import io.github.metavacua.rule11.shared.Checks;

/**
 * A reference to an element of the metadata block, as the {@code refersTo} attribute writes it: {@code #mclean} refers to the element whose {@code eId} is
 * {@code mclean}, such as a {@code TLCPerson} in the {@code references} of the metadata.
 *
 * @param eId the eId of the element referred to, without the number sign
 */
public record MetaReference(String eId) {

  public MetaReference {
    Checks.identifier(eId, "the eId of an element of the metadata");
  }

  /** The reference written as a {@code refersTo} value, such as {@code #mclean}. */
  public static MetaReference parse(String refersTo) {
    if (!refersTo.startsWith("#")) throw new IllegalArgumentException("a reference to the metadata starts with '#': '" + refersTo + "'");
    return new MetaReference(refersTo.substring(1));
  }

  /** The value of a {@code refersTo} attribute: {@code #} and the eId. */
  public String refersTo() { return "#" + eId; }
}
