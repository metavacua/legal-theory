package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_UNREP;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S2;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/** A party who is unrepresented and signs personally. */
@Provision({A_S1_UNREP, A_S2})
public record UnrepresentedParty(String name, ContactDetails contact) implements Signer {

  public UnrepresentedParty {
    Checks.nonBlank(name, "the party's name");
    Objects.requireNonNull(contact, "contact");
  }
}
