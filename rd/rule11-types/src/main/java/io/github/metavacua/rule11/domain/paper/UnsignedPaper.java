package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S4_UNSIGNED;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/** An unsigned paper. It can be signed, and only an unsigned paper can be: signing a signed paper does not compile. */
@Provision(A_S4_UNSIGNED)
public record UnsignedPaper<R extends Regime>(PaperContent<R> content) implements Paper<R> {

  public UnsignedPaper {
    Objects.requireNonNull(content, "content");
  }

  /** A new unsigned paper. */
  public static <R extends Regime> UnsignedPaper<R> draft(R regime, Header header, Body body) {
    return new UnsignedPaper<>(new PaperContent<>(regime, header, body));
  }

  /**
   * Binds the paper to a signature that a person supplied. The model never produces a signature, and it does not check the digest that the signature holds against
   * the content of the paper: the digest is of the paper's document, which the domain does not know. A reader can recompute it from the document.
   */
  public SignedPaper<R> sign(Signature signature) { return new SignedPaper<>(content, signature); }

  /**
   * Another paper made from the same record: the factual contentions with the given ids, and the legal contentions that rely on them. This is an
   * essay on demand. The new paper has its own id and title, supplied by the caller, as any author's title is.
   */
  public UnsignedPaper<R> restrictedTo(PaperId newId, Statement newTitle, Set<FactId> factIds) {
    Body b = content.body();
    List<FactualContention> facts = b.facts().stream().filter(f -> factIds.contains(f.id())).toList();
    Set<FactId> keptFacts = new HashSet<>();
    for (FactualContention f : facts) keptFacts.add(f.id());
    Set<ContentionId> keptLegal = new HashSet<>();
    for (SupportsLink l : b.links()) if (keptFacts.contains(l.fact())) keptLegal.add(l.legal());
    List<LegalContention> legal = b.legal().stream().filter(c -> keptLegal.contains(c.id())).toList();
    List<SupportsLink> links = b.links().stream().filter(l -> keptLegal.contains(l.legal()) && keptFacts.contains(l.fact())).toList();
    Denials denials = b.denials();
    return draft(content.regime(), content.header().retitled(newId, newTitle), new Body(b.purpose(), legal, facts, denials, links, b.verification(), b.inquiry()));
  }
}
