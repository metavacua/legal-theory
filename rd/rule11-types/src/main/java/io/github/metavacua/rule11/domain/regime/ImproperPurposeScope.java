package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;

import io.github.metavacua.rule11.rule.Provision;

/** "Any improper purpose" (Rule 11) against "primarily for an improper purpose" (a parameter of another regime). */
@Provision(B_1_PURPOSE)
public enum ImproperPurposeScope { ANY, PRIMARILY }
