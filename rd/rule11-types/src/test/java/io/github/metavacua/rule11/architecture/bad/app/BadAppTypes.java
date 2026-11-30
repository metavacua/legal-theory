package io.github.metavacua.rule11.architecture.bad.app;

import io.github.metavacua.rule11.architecture.bad.persistence.BadPersistenceTypes;

/** The wiring, which may know persistence: the sample that the rule about who knows persistence must not report; see {@link io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes}. */
public final class BadAppTypes {

  private BadAppTypes() { }

  /** The wiring knows persistence. */
  public record KnowsPersistence(BadPersistenceTypes.Marker persistence) { }
}
