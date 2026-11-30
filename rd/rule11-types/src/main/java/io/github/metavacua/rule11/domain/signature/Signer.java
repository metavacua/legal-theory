package io.github.metavacua.rule11.domain.signature;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_SIGNED;
import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_UNREP;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_CERTIFIER;

import io.github.metavacua.rule11.rule.Provision;

/** Who signs: "an attorney of record in the attorney's name", or "a party personally if the party is unrepresented". There is no third kind. */
@Provision({A_S1_SIGNED, A_S1_UNREP, B_LEAD_CERTIFIER})
public sealed interface Signer permits AttorneyOfRecord, UnrepresentedParty {

  String name();

  ContactDetails contact();
}
