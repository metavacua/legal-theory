package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_PAPER;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * What identifies a paper: its category, its title, the court it is presented to if it names one, the matter, who presents it, and when. A paper that has not been
 * presented to a court, or is for another body, names none, and says nothing about it.
 */
@Provision({A_S1_PAPER, B_LEAD_PRESENTING})
public record Header(PaperId id, PaperCategory category, Statement title, Optional<Court> court, Statement matter, Statement proponent, LocalDate date) {

  public Header {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(category, "category");
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(court, "court");
    Objects.requireNonNull(matter, "matter");
    Objects.requireNonNull(proponent, "proponent");
    Objects.requireNonNull(date, "date");
  }

  /** The same header under another id and title: another paper made from the same record. */
  public Header retitled(PaperId newId, Statement newTitle) { return new Header(newId, category, newTitle, court, matter, proponent, date); }
}
