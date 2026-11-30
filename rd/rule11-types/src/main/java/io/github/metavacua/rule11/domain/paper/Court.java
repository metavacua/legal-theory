package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/** The court to which a paper is presented ("By presenting to the court a pleading, written motion, or other paper"). */
@Provision(B_LEAD_PRESENTING)
public record Court(String name) {

  public Court {
    Checks.nonBlank(name, "court name");
  }
}
