package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_IDENTIFIED;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_IDENTIFIED;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * "Specifically so identified": what is identified, why it is likely to have support, and the further investigation or discovery that will be
 * made, each as the signer states it. The rule asks for specific identification and does not say more; a detail the signer does not state is
 * {@link Detail.NotStated}, and the model shows it as not stated rather than inventing it.
 */
@Provision({B_3_IDENTIFIED, B_4_IDENTIFIED})
public record Identification(Statement what, Detail whyLikely, Detail plan) {

  public Identification {
    Objects.requireNonNull(what, "what");
    Objects.requireNonNull(whyLikely, "whyLikely");
    Objects.requireNonNull(plan, "plan");
  }

  /** An identification of which the signer states only what it is. */
  public static Identification of(Statement what) { return new Identification(what, new Detail.NotStated(), new Detail.NotStated()); }
}
