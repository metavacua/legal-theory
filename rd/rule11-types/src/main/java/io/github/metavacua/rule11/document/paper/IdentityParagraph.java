package io.github.metavacua.rule11.document.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_PAPER;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.StructureId;

/** The paragraph of the identity: what the paper is, the court if the paper names one, who presents it, when, and in what matter, in this order. */
@Provision({A_S1_PAPER, B_LEAD_PRESENTING})
public record IdentityParagraph(CategorySentence category, Optional<CourtSentence> court, ProponentSentence proponent, DateSentence date, MatterSentence matter) implements Paragraph {

  public IdentityParagraph {
    Objects.requireNonNull(category, "category");
    Objects.requireNonNull(court, "court");
    Objects.requireNonNull(proponent, "proponent");
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(matter, "matter");
  }

  @Override public String id() { return StructureId.IDENTITY_1.value(); }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() {
    List<Sentence> all = new ArrayList<>(List.of(category));
    court.ifPresent(all::add);
    all.addAll(List.of(proponent, date, matter));
    return List.copyOf(all);
  }
}
