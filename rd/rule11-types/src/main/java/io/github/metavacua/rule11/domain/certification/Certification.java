package io.github.metavacua.rule11.domain.certification;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_CERTIFIER;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_INQUIRY;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_STANDARD;

import java.util.Objects;
import java.util.Set;

import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.signature.Signer;
import io.github.metavacua.rule11.rule.Provision;

/**
 * The certification, as the human act it is, recorded: who certified, by which act of presenting, to what standard, after what inquiry. "By presenting
 * to the court a pleading ... an attorney or unrepresented party certifies that ..." The model records a certification that a person made and never
 * makes one.
 */
@Provision({B_LEAD_CERTIFIER, B_LEAD_STANDARD, B_LEAD_INQUIRY})
public record Certification<R extends Regime>(R regime, Signer certifier, Presentation presentation, Set<Attitude> standard, Inquiry inquiry) {

  public Certification {
    Objects.requireNonNull(regime, "regime");
    Objects.requireNonNull(certifier, "certifier");
    Objects.requireNonNull(presentation, "presentation");
    Objects.requireNonNull(standard, "standard");
    standard = Set.copyOf(standard);
    Objects.requireNonNull(inquiry, "inquiry");
  }
}
