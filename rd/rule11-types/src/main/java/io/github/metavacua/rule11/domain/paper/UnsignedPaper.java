package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S4_UNSIGNED;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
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
   * essay on demand. The new paper has its own id and title, supplied by the caller, as any author's title is. Its contentions are the paper's own, with their ids and
   * their numbers, so that a number that the text of one names means the same contention in the new paper as in this one, if that contention is there.
   *
   * <p>A contention is kept only if every contention that its text names ({@link Body#references()}) is kept. A selection that kept legal contention 6, which names
   * legal contentions 1 to 5, and not legal contention 5, would send its reader to a contention that the paper does not have. So a contention that names one that is not kept
   * is left out, whether it was asked for or relies on what was; leaving it out leaves out the contentions that name it, and so on, until none that is left names one that is
   * not. A legal contention is kept only if it relies on a kept factual contention as well, so a legal contention that relied on nothing but what was left out goes too. What
   * is kept is the largest set of the contentions asked for, and of those that rely on them, that names nothing outside itself: it does not depend on the order in which
   * the contentions are looked at. A factual contention that was asked for can be left out, and the selection can have none.
   */
  public UnsignedPaper<R> restrictedTo(PaperId newId, Statement newTitle, Set<FactId> factIds) {
    Body b = content.body();
    Set<ContentionRef> kept = new HashSet<>();
    for (FactualContention f : b.facts()) if (factIds.contains(f.id())) kept.add(new ContentionRef.Factual(f.id()));
    for (SupportsLink l : b.links()) if (kept.contains(new ContentionRef.Factual(l.fact()))) kept.add(new ContentionRef.Legal(l.legal()));
    for (Set<ContentionRef> out = leftOut(kept, b); !out.isEmpty(); out = leftOut(kept, b)) kept.removeAll(out);

    List<FactualContention> facts = b.facts().stream().filter(f -> kept.contains(new ContentionRef.Factual(f.id()))).toList();
    List<LegalContention> legal = b.legal().stream().filter(c -> kept.contains(new ContentionRef.Legal(c.id()))).toList();
    List<SupportsLink> links = b.links().stream().filter(l -> kept.contains(new ContentionRef.Legal(l.legal())) && kept.contains(new ContentionRef.Factual(l.fact()))).toList();
    Set<Reference> references = b.references().stream().filter(r -> kept.contains(r.from()) && kept.contains(r.to())).collect(Collectors.toUnmodifiableSet());
    return draft(content.regime(), content.header().retitled(newId, newTitle),
        new Body(b.purpose(), legal, facts, b.denials(), links, b.verification(), b.inquiry(), references));
  }

  /** The contentions among those kept that are not to be: those that name a contention that is not kept, and the legal contentions that rely on no factual contention that is kept. */
  private static Set<ContentionRef> leftOut(Set<ContentionRef> kept, Body body) {
    Set<ContentionRef> out = body.references().stream().filter(r -> kept.contains(r.from()) && !kept.contains(r.to())).map(Reference::from).collect(Collectors.toCollection(HashSet::new));
    Set<ContentionRef> supported = body.links().stream().filter(l -> kept.contains(new ContentionRef.Factual(l.fact()))).map(l -> new ContentionRef.Legal(l.legal())).collect(Collectors.toSet());
    for (LegalContention c : body.legal()) {
      ContentionRef legal = new ContentionRef.Legal(c.id());
      if (kept.contains(legal) && !supported.contains(legal)) out.add(legal);
    }
    return out;
  }
}
