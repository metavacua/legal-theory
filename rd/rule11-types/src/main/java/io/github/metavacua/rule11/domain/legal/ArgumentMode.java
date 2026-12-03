package io.github.metavacua.rule11.domain.legal;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_MODES;

import io.github.metavacua.rule11.rule.Provision;

/** "Extending, modifying, or reversing existing law or ... establishing new law": the four modes of a nonfrivolous argument. */
@Provision(B_2_MODES)
public enum ArgumentMode { EXTEND, MODIFY, REVERSE, ESTABLISH_NEW_LAW }
