package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_PAPER;
import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import io.github.metavacua.rule11.rule.Provision;

/** The categories of paper: the three that Rule 11(a) governs, and the five of disclosure and discovery that Rule 11(d) excludes. */
@Provision({A_S1_PAPER, D_S1})
public enum PaperCategory {
  PLEADING, WRITTEN_MOTION, OTHER_PAPER,
  DISCLOSURE, DISCOVERY_REQUEST, DISCOVERY_RESPONSE, DISCOVERY_OBJECTION, DISCOVERY_MOTION;

  /** The categories of disclosure and discovery. */
  public static final Set<PaperCategory> DISCOVERY = Collections.unmodifiableSet(
      EnumSet.of(DISCLOSURE, DISCOVERY_REQUEST, DISCOVERY_RESPONSE, DISCOVERY_OBJECTION, DISCOVERY_MOTION));
}
