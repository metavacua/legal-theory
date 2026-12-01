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

/**
 * A factual contention that is specifically so identified: the contention's own sentence, which is what identifies it; then, in this order and only if the signer
 * states them, what else is identified, why support is likely, the further investigation or discovery, and where the identification is made.
 */
@Provision({B_3_IDENTIFIED, B_3_ANTICIPATED})
public record IdentifiedParagraph(String id, int number, StatementSentence contention, Optional<SpecificSentence> specific, Optional<LikelySentence> likely,
                                  Optional<PlanSentence> plan, Optional<IdentifiedAtSentence> source) implements Paragraph {

  public IdentifiedParagraph {
    Checks.identifier(id, "a paragraph id");
    Checks.itemNumber(number, "a paragraph");
    Objects.requireNonNull(contention, "contention");
    Objects.requireNonNull(specific, "specific");
    Objects.requireNonNull(likely, "likely");
    Objects.requireNonNull(plan, "plan");
    Objects.requireNonNull(source, "source");
  }

  @Override public Optional<Heading> heading() { return Optional.of(Heading.of(Numeral.item(number))); }

  @Override public List<Sentence> sentences() {
    List<Sentence> all = new ArrayList<>(List.of(contention));
    specific.ifPresent(all::add);
    likely.ifPresent(all::add);
    plan.ifPresent(all::add);
    source.ifPresent(all::add);
    return List.copyOf(all);
  }
}
