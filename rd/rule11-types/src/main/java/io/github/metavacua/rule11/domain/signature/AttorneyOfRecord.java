package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S2;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/** An attorney of record, signing in the attorney's own name. */
@Provision({A_S1_SIGNED, A_S2})
public record AttorneyOfRecord(String name, ContactDetails contact) implements Signer {

  public AttorneyOfRecord {
    Checks.nonBlank(name, "the attorney's name");
    Objects.requireNonNull(contact, "contact");
  }
}
