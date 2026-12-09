package io.github.metavacua.rule11.architecture.bad.document;

import io.github.metavacua.rule11.architecture.bad.domain.BadDomainTypes;

/** Deliberately bad classes of the {@code document} package; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadDocumentTypes {

  private BadDocumentTypes() { }

  /** document must not know the domain. */
  public record ImportsDomain(BadDomainTypes.Marker domain) { }
}
