package io.github.metavacua.rule11.architecture.bad.render;

import io.github.metavacua.rule11.architecture.bad.domain.BadDomainTypes;

/** Deliberately bad classes of the {@code render} package; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadRenderTypes {

  private BadRenderTypes() { }

  /** A fine renderer-side type, for the others to point at. */
  public record Marker() { }

  /** render must not import domain. */
  public record ImportsDomain(BadDomainTypes.Marker domain) { }

  /** Only render.xml may use javax.xml.stream. */
  public record UsesStax(javax.xml.stream.XMLStreamWriter writer) { }

  /** An implementation of Renderer that can be extended. */
  public static class LooseRenderer implements Renderer { }
}
