package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.B_1_EXAMPLES;
import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;

import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/** The signer's declared purpose: Rule 11(b)(1), "it is not being presented for any improper purpose, such as to harass, cause unnecessary delay, or needlessly increase the cost of litigation". */
@Provision({B_1_PURPOSE, B_1_EXAMPLES})
public record PurposeStatement(Statement text) {

  public PurposeStatement {
    Objects.requireNonNull(text, "text");
  }
}
