package io.github.metavacua.rule11.domain.certification;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_ACTS;

import io.github.metavacua.rule11.rule.Provision;

/** "Whether by signing, filing, submitting, or later advocating it": the four acts that count as presenting a paper to the court. */
@Provision(B_LEAD_ACTS)
public enum PresentingAct { SIGNING, FILING, SUBMITTING, LATER_ADVOCATING }
