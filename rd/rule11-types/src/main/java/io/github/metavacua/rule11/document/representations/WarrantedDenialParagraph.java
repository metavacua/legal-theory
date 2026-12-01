package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_WARRANTED;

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

/** A denial, then the evidence on which it is warranted, then, for each item of evidence that has one, the means by which it yields what the denial rests on. */
@Provision(B_4_WARRANTED)
public record WarrantedDenialParagraph(String id, int number, StatementSentence denial, WarrantedOnEvidenceSentence basis, List<DerivationSentence> derivations) implements Paragraph {

  public WarrantedDenialParagraph {
    Checks.identifier(id, "a paragraph id");
    Checks.itemNumber(number, "a paragraph");
    Objects.requireNonNull(denial, "denial");
    Objects.requireNonNull(basis, "basis");
    Objects.requireNonNull(derivations, "derivations");
    derivations = List.copyOf(derivations);
  }

  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(Numeral.item(number))); }

  @Override public List<Sentence> sentences() {
    List<Sentence> all = new ArrayList<>(List.of(denial, basis));
    all.addAll(derivations);
    return List.copyOf(all);
  }
}
