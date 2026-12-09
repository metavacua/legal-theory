package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_ANTICIPATED;
import static io.github.metavacua.rule11.rule.ProvisionId.B_3_IDENTIFIED;
import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;

import io.github.metavacua.rule11.rule.Provision;

/** "The factual contentions have evidentiary support or, if specifically so identified, will likely have evidentiary support after ... further investigation or discovery": exactly these two. */
@Provision({B_3_SUPPORT, B_3_IDENTIFIED, B_3_ANTICIPATED})
public sealed interface FactSupport permits Evidenced, Anticipated {
}
