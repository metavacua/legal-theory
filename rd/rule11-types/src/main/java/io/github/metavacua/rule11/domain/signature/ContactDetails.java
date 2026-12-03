package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S2;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/** "The signer's address, e-mail address, and telephone number": the paper must state all three. */
@Provision(A_S2)
public record ContactDetails(String address, String email, String telephone) {

  public ContactDetails {
    Checks.nonBlank(address, "address");
    Checks.nonBlank(email, "e-mail address");
    Checks.nonBlank(telephone, "telephone number");
  }
}
