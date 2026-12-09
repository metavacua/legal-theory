package io.github.metavacua.rule11.domain.event;

import static io.github.metavacua.rule11.rule.ProvisionId.C_6_S1;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/** The content that an order imposing a sanction must carry: it "must describe the sanctioned conduct and explain the basis for the sanction". Recorded as data if one exists; the model never makes one. */
@Provision(C_6_S1)
public record SanctionOrder(Statement sanctionedConduct, Statement basis) {

  public SanctionOrder {
    Objects.requireNonNull(sanctionedConduct, "sanctionedConduct");
    Objects.requireNonNull(basis, "basis");
  }
}
