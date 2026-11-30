package io.github.metavacua.rule11.architecture.bad.render;

import io.github.metavacua.rule11.architecture.bad.domain.BadDomainTypes;

/** Deliberately bad classes of the {@code render} package; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadRenderTypes {

  private BadRenderTypes() { }

  /** A fine renderer-side type, for the others to point at. */
  public record Marker() { }

  /** render must not import domain. */
  public record ImportsDomain(BadDomainTypes.Marker domain) { }

  /** The render packages may use the JDK's XML: this is the sample that no rule about XML may report. */
  public record UsesXml(org.w3c.dom.Document document) { }

  /** An implementation of Renderer that can be extended. */
  public static class LooseRenderer implements Renderer { }
}
