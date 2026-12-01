package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_ANTICIPATED;
import static io.github.metavacua.rule11.rule.ProvisionId.B_3_IDENTIFIED;

import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The contention will likely have evidentiary support after a reasonable opportunity for further investigation or discovery, and is specifically so identified.
 * Being anticipated IS the paper's specific identification of that contention: the paper places it under the rule's second alternative, and the contention's own text
 * is what says what is expected to be found. The record holds, as the signer states them, what else the signer says of the identification, and each is absent when the
 * signer states nothing beyond the contention's own sentence: nothing is invented for it, and nothing is said twice.
 *
 * @param what what is identified, for a paper whose contention does not itself say what is expected to be found; shown as the signer's own sentence, once
 * @param whyLikely why the contention is likely to have support, if the signer says
 * @param plan the further investigation or discovery that will be made, if the signer says
 * @param source where the identification is made, as a label and the file it is in if there is one, if the signer names a place
 */
@Provision({B_3_IDENTIFIED, B_3_ANTICIPATED})
public record Anticipated(Optional<Statement> what, Optional<Statement> whyLikely, Optional<Statement> plan, Optional<SourceRef> source) implements FactSupport {

  public Anticipated {
    Objects.requireNonNull(what, "what");
    Objects.requireNonNull(whyLikely, "whyLikely");
    Objects.requireNonNull(plan, "plan");
    Objects.requireNonNull(source, "source");
  }
}
