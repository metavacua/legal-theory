package io.github.metavacua.rule11.domain.certification;

import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_INQUIRY;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The inquiry that the signer made, "reasonable under the circumstances": the facts a reader would weigh, recorded as data. Whether the inquiry
 * was reasonable is for a reader to judge; the model does not.
 */
@Provision(B_LEAD_INQUIRY)
public record Inquiry(List<Statement> sourcesConsulted, Statement timeAvailable, Statement relianceOnOthers, LocalDate date) {

  public Inquiry {
    Objects.requireNonNull(sourcesConsulted, "sourcesConsulted");
    sourcesConsulted = List.copyOf(sourcesConsulted);
    Objects.requireNonNull(timeAvailable, "timeAvailable");
    Objects.requireNonNull(relianceOnOthers, "relianceOnOthers");
    Objects.requireNonNull(date, "date");
  }
}
