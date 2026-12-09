package io.github.metavacua.rule11.domain.event;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S4_CORRECTED;

import java.time.LocalDate;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;

/** "Unless the omission is promptly corrected after being called to the attorney's or party's attention": the two dates of that event, recorded as data. */
@Provision(A_S4_CORRECTED)
public record SignatureCorrection(LocalDate calledToAttention, LocalDate corrected) {

  public SignatureCorrection {
    Objects.requireNonNull(calledToAttention, "calledToAttention");
    Objects.requireNonNull(corrected, "corrected");
    if (corrected.isBefore(calledToAttention)) throw new IllegalArgumentException("the omission cannot be corrected before it is called to attention");
  }
}
