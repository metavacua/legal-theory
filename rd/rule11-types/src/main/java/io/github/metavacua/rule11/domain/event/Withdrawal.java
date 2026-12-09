package io.github.metavacua.rule11.domain.event;

import static io.github.metavacua.rule11.rule.ProvisionId.C_2_S2_EVENTS;

import java.time.LocalDate;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;

/** A withdrawal of a challenged unit: an event, recorded as data. */
@Provision(C_2_S2_EVENTS)
public record Withdrawal(ChallengedUnit unit, LocalDate date) {

  public Withdrawal {
    Objects.requireNonNull(unit, "unit");
    Objects.requireNonNull(date, "date");
  }
}
