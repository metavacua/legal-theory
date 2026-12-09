package io.github.metavacua.rule11.domain.legal;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_CONTENTIONS;

import io.github.metavacua.rule11.rule.Provision;

/** "The claims, defenses, and other legal contentions": the three kinds. They have the same shape, so they are constants, not three types. */
@Provision(B_2_CONTENTIONS)
public enum ContentionKind { CLAIM, DEFENSE, OTHER }
