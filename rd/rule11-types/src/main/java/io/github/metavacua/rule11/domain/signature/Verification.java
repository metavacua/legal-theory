package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S3;

import io.github.metavacua.rule11.rule.Provision;

/** "A pleading need not be verified or accompanied by an affidavit" unless a rule or statute says so: a paper is either not verified or verified by an affidavit. */
@Provision(A_S3)
public sealed interface Verification permits NotRequired, Verified {
}
