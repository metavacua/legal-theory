package io.github.metavacua.rule11.document.paper;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;

/** The paragraph of the identity: five sentences, in a fixed order. */
public record IdentityParagraph(CategorySentence category, CourtSentence court, ProponentSentence proponent, DateSentence date, MatterSentence matter) implements Paragraph {

  public IdentityParagraph {
    Objects.requireNonNull(category, "category");
    Objects.requireNonNull(court, "court");
    Objects.requireNonNull(proponent, "proponent");
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(matter, "matter");
  }

  @Override public String id() { return "identity_1"; }
  @Override public Optional<Heading> heading() { return Optional.empty(); }
  @Override public List<Sentence> sentences() { return List.of(category, court, proponent, date, matter); }
}
