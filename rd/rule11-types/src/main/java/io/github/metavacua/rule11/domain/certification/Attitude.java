package io.github.metavacua.rule11.domain.certification;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_STANDARD;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import io.github.metavacua.rule11.rule.Provision;

/** "To the best of the person's knowledge, information, and belief": the three attitudes of the standard. */
@Provision(B_LEAD_STANDARD)
public enum Attitude {
  KNOWLEDGE, INFORMATION, BELIEF;

  /** All three, as the rule says. */
  public static final Set<Attitude> ALL = Collections.unmodifiableSet(EnumSet.allOf(Attitude.class));
}
