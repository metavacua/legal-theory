package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.D_S1;

import java.util.Objects;

import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.rule.Provision;

/**
 * The paper without its signature: everything about a paper that does not depend on whether it is signed, which is the regime it is presented under, its
 * header and its body. (The name is not {@code Content}, because the document has a {@code Content} of its own, the author's span of text.) The
 * invariants that depend on the regime, and on the header and the body together, live here, once. Rule 11(d): "This rule does not apply to disclosures and discovery requests,
 * responses, objections, and motions", so a paper of such a category cannot be built under a regime that excludes it. The document has a node for the paper and one for each
 * contention and denial of it, and a node has one id, so no contention or denial has the id of the paper.
 */
@Provision(D_S1)
public record PaperContent<R extends Regime>(R regime, Header header, Body body) {

  public PaperContent {
    Objects.requireNonNull(regime, "regime");
    Objects.requireNonNull(header, "header");
    Objects.requireNonNull(body, "body");
    if (regime.excludedCategories().contains(header.category()))
      throw new IllegalArgumentException("outside the scope of " + regime.citation() + ": a paper of the category " + header.category());
    if (body.ids().contains(header.id().value()))
      throw new IllegalArgumentException("the id " + header.id() + " is the id of the paper and of a contention or a denial of it: the document has a node for each, and a node has one id");
  }
}
