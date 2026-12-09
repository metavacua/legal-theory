package io.github.metavacua.rule11.domain.legal;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_ARGUMENT;
import static io.github.metavacua.rule11.rule.ProvisionId.B_2_EXISTING;

import io.github.metavacua.rule11.rule.Provision;

/** "Warranted by existing law or by a nonfrivolous argument ...": exactly these two alternatives. */
@Provision({B_2_EXISTING, B_2_ARGUMENT})
public sealed interface Warrant permits ExistingLaw, NonfrivolousArgument {
}
