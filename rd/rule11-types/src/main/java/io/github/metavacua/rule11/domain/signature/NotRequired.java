package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S3;

import io.github.metavacua.rule11.rule.Provision;

/** The default: the paper need not be verified. */
@Provision(A_S3)
public record NotRequired() implements Verification {
}
