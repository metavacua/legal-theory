package io.github.metavacua.rule11.architecture.bad.compose;

import io.github.metavacua.rule11.architecture.bad.render.BadRenderTypes;

/** Deliberately bad classes of the {@code compose} package; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadComposeTypes {

  private BadComposeTypes() { }

  /** compose must not import a renderer. */
  public record ImportsRender(BadRenderTypes.Marker renderer) { }
}
