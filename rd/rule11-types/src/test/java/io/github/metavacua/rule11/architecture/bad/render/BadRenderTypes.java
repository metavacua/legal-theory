package io.github.metavacua.rule11.architecture.bad.render;

import io.github.metavacua.rule11.architecture.bad.domain.BadDomainTypes;
import io.github.metavacua.rule11.architecture.bad.persistence.BadPersistenceTypes;

/** Deliberately bad classes of the {@code render} package; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadRenderTypes {

  private BadRenderTypes() { }

  /** A fine renderer-side type, for the others to point at. */
  public record Marker() { }

  /** render must not import domain. */
  public record ImportsDomain(BadDomainTypes.Marker domain) { }

  /** render must not import persistence. */
  public record ImportsPersistence(BadPersistenceTypes.Marker persistence) { }

  /** An exception that a domain class names in a throws clause. */
  public static final class Failure extends RuntimeException {
    private static final long serialVersionUID = 1L;
  }

  /** An annotation that a domain class carries. */
  public @interface Mark { }

  /** The render packages may use the JDK's XML: this is the sample that no rule about XML may report. */
  public record UsesXml(org.w3c.dom.Document document) { }

  /** An implementation of Renderer that can be extended. */
  public static class LooseRenderer implements Renderer { }
}
