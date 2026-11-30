package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;

import java.util.Objects;

import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.rule.Provision;

/**
 * The paper without its signature: everything about a paper that does not depend on whether it is signed, which is the regime it is presented under, its
 * header and its body. (The name is not {@code Content}, because the document has a {@code Content} of its own, the author's span of text.) The
 * invariant that depends on the regime lives here, once. Rule 11(d): "This rule does not apply to disclosures and discovery requests,
 * responses, objections, and motions", so a paper of such a category cannot be built under a regime that excludes it.
 */
@Provision(D_S1)
public record PaperContent<R extends Regime>(R regime, Header header, Body body) {

  public PaperContent {
    Objects.requireNonNull(regime, "regime");
    Objects.requireNonNull(header, "header");
    Objects.requireNonNull(body, "body");
    if (regime.excludedCategories().contains(header.category()))
      throw new IllegalArgumentException("outside the scope of " + regime.citation() + ": a paper of the category " + header.category());
  }
}
