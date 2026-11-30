package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_ANTICIPATED;
import static io.github.metavacua.rule11.rule.ProvisionId.B_3_IDENTIFIED;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.StatementSentence;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/** A factual contention that is specifically so identified; then what the signer states of the identification, and where it is made. */
@Provision({B_3_IDENTIFIED, B_3_ANTICIPATED})
public record IdentifiedParagraph(String id, int number, StatementSentence contention, List<IdentificationGroup> identifications, Optional<IdentifiedAtSentence> source) implements Paragraph {

  public IdentifiedParagraph {
    Checks.identifier(id, "a paragraph id");
    Objects.requireNonNull(contention, "contention");
    identifications = List.copyOf(identifications);
    Objects.requireNonNull(source, "source");
  }

  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(Numeral.item(number))); }

  @Override public List<Sentence> sentences() {
    List<Sentence> all = new ArrayList<>(List.of(contention));
    for (IdentificationGroup g : identifications) all.addAll(g.sentences());
    source.ifPresent(all::add);
    return List.copyOf(all);
  }
}
