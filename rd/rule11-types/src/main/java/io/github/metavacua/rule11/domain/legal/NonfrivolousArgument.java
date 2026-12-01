package io.github.metavacua.rule11.domain.legal;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_ARGUMENT;
import static io.github.metavacua.rule11.rule.ProvisionId.B_2_MODES;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Warranted by a nonfrivolous argument for extending, modifying or reversing existing law, or for establishing new law. The signer's statement
 * of the argument is kept as written; the anchors are the existing law that the argument builds on, if any is cited.
 */
@Provision({B_2_ARGUMENT, B_2_MODES})
public record NonfrivolousArgument(ArgumentMode mode, Statement argument, List<Authority> anchors) implements Warrant {

  public NonfrivolousArgument {
    Objects.requireNonNull(mode, "mode");
    Objects.requireNonNull(argument, "argument");
    Objects.requireNonNull(anchors, "anchors");
    anchors = List.copyOf(anchors);
  }
}
