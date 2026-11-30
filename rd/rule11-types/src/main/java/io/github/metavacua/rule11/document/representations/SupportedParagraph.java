package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;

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

/** A factual contention, then its evidentiary support, then any further identification the signer states. */
@Provision(B_3_SUPPORT)
public record SupportedParagraph(String id, int number, StatementSentence contention, SupportSentence support, List<IdentificationGroup> identifications) implements Paragraph {

  public SupportedParagraph {
    Checks.identifier(id, "a paragraph id");
    Objects.requireNonNull(contention, "contention");
    Objects.requireNonNull(support, "support");
    identifications = List.copyOf(identifications);
  }

  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(Numeral.item(number))); }

  @Override public List<Sentence> sentences() {
    List<Sentence> all = new ArrayList<>(List.of(contention, support));
    for (IdentificationGroup g : identifications) all.addAll(g.sentences());
    return List.copyOf(all);
  }
}
