package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S1_PAPER;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_PRESENTING;

import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.rule.Provision;

/**
 * "Every pleading, written motion, and other paper": a paper is unsigned or signed, and those are two types, because they differ in what they hold.
 * The state is the type of the value, not a flag and not a phantom type argument: what can be done to a paper (sign it, compose its document, present
 * it) is then what the compiler allows for its type. R is the regime the paper is presented under, and its value is kept.
 */
@Provision({A_S1_PAPER, B_LEAD_PRESENTING})
public sealed interface Paper<R extends Regime> permits UnsignedPaper, SignedPaper {

  PaperContent<R> content();

  default PaperId id() { return content().header().id(); }

  default R regime() { return content().regime(); }

  default Header header() { return content().header(); }

  default Body body() { return content().body(); }
}
