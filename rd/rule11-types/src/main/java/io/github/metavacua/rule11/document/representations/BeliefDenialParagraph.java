package io.github.metavacua.rule11.document.representations;

import static io.github.metavacua.rule11.rule.ProvisionId.B_4_BELIEF;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_IDENTIFIED;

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

/** A denial, then the belief or lack of information on which it is reasonably based, specifically so identified. */
@Provision({B_4_IDENTIFIED, B_4_BELIEF})
public record BeliefDenialParagraph(String id, int number, StatementSentence denial, BeliefSentence belief) implements Paragraph {

  public BeliefDenialParagraph {
    Checks.identifier(id, "a paragraph id");
    Checks.itemNumber(number, "a paragraph");
    Objects.requireNonNull(denial, "denial");
    Objects.requireNonNull(belief, "belief");
  }

  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(Numeral.item(number))); }
  @Override public List<Sentence> sentences() { return List.of(denial, belief); }
}
