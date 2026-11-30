package io.github.metavacua.rule11.architecture.bad.rule;

import io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes;

/** Deliberately bad classes of the {@code rule} package; see {@link BadSharedTypes}. */
public final class BadRuleTypes {

  private BadRuleTypes() { }

  /** rule must not import shared. */
  public record ImportsShared(BadSharedTypes.ImportsDomain shared) { }
}
