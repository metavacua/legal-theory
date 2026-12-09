package io.github.metavacua.rule11.architecture.bad.shared;

import io.github.metavacua.rule11.architecture.bad.domain.BadDomainTypes;

/**
 * Deliberately bad classes, for showing that the architecture rules can fail. They live under the root package {@code ...architecture.bad}, with the
 * structure of the real packages, and the rules are run over them as over the real classes. Nothing here is used by the model.
 */
public final class BadSharedTypes {

  private BadSharedTypes() { }

  /** shared must not import domain. */
  public record ImportsDomain(BadDomainTypes.Marker domain) { }
}
