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

/** A factual contention, then its evidentiary support, then, for each item of evidence that has one, the means by which it yields what the contention states. */
@Provision(B_3_SUPPORT)
public record SupportedParagraph(String id, int number, StatementSentence contention, SupportSentence support, List<DerivationSentence> derivations) implements Paragraph {

  public SupportedParagraph {
    Checks.identifier(id, "a paragraph id");
    Checks.itemNumber(number, "a paragraph");
    Objects.requireNonNull(contention, "contention");
    Objects.requireNonNull(support, "support");
    Objects.requireNonNull(derivations, "derivations");
    derivations = List.copyOf(derivations);
  }

  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(Numeral.item(number))); }

  @Override public List<Sentence> sentences() {
    List<Sentence> all = new ArrayList<>(List.of(contention, support));
    all.addAll(derivations);
    return List.copyOf(all);
  }
}
