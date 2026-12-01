package io.github.metavacua.rule11.domain.paper;

import static io.github.metavacua.rule11.rule.ProvisionId.A_S3;
import static io.github.metavacua.rule11.rule.ProvisionId.B_1_PURPOSE;
import static io.github.metavacua.rule11.rule.ProvisionId.B_2_CONTENTIONS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_3_CONTENTIONS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_4_DENIALS;
import static io.github.metavacua.rule11.rule.ProvisionId.B_LEAD_INQUIRY;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.signature.Verification;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.shared.StructureId;

/**
 * What a paper represents to the court, under Rule 11(b): its purpose, its legal contentions, its factual contentions, its denials; and whether
 * it is verified. An identifier names one thing in a body, whether that thing is a legal contention, a factual contention or a denial (the document
 * has a node for each, and a node has one id), and it is not one that the structure of the document uses for a node of its own ({@link StructureId}); the numbers of the
 * contentions of one kind are distinct; and a link, and a reference, refers to contentions that the body has.
 *
 * @param links      which factual contentions each legal contention relies on: they decide what a selection of the paper contains, and assert nothing in a document
 * @param inquiry    the signer's own account of the inquiry that was made before the paper was presented, if the signer gives one: the certification is "formed
 *                   after an inquiry reasonable under the circumstances". The model holds the account and does not weigh it; whether the inquiry was reasonable is for a reader
 * @param references the contentions that the text of a contention names by their numbers ("for the reasons in contention 1"), as the preparer of the paper typed them: a
 *                   selection of the paper has no contention that names one that the selection lacks ({@link UnsignedPaper#restrictedTo}), and a document asserts nothing of them.
 *                   A number in a text that nobody typed as a reference is not one: the model does not read the texts of the contentions
 */
@Provision({B_1_PURPOSE, B_2_CONTENTIONS, B_3_CONTENTIONS, B_4_DENIALS, A_S3, B_LEAD_INQUIRY})
public record Body(PurposeStatement purpose, List<LegalContention> legal, List<FactualContention> facts, Denials denials,
                   List<SupportsLink> links, Verification verification, Optional<Statement> inquiry, Set<Reference> references) {

  /** A body whose signer gives no account of the inquiry, and whose contentions name no other contention. */
  public Body(PurposeStatement purpose, List<LegalContention> legal, List<FactualContention> facts, Denials denials, List<SupportsLink> links, Verification verification) {
    this(purpose, legal, facts, denials, links, verification, Optional.empty(), Set.of());
  }

  public Body {
    Objects.requireNonNull(purpose, "purpose");
    Objects.requireNonNull(legal, "legal");
    legal = List.copyOf(legal);
    Objects.requireNonNull(facts, "facts");
    facts = List.copyOf(facts);
    Objects.requireNonNull(denials, "denials");
    Objects.requireNonNull(links, "links");
    links = List.copyOf(links);
    Objects.requireNonNull(verification, "verification");
    Objects.requireNonNull(inquiry, "inquiry");
    Objects.requireNonNull(references, "references");
    references = Set.copyOf(references);

    // the ids of the three kinds, as text: they are one namespace
    Set<String> legalIds = new HashSet<>();
    Set<Integer> legalNumbers = new HashSet<>();
    for (LegalContention c : legal) {
      if (!legalIds.add(c.id().value())) throw new IllegalArgumentException("two legal contentions have the id " + c.id());
      if (!legalNumbers.add(c.number())) throw new IllegalArgumentException("two legal contentions are numbered " + c.number());
    }
    Set<String> factIds = new HashSet<>();
    Set<Integer> factNumbers = new HashSet<>();
    for (FactualContention f : facts) {
      if (!factIds.add(f.id().value())) throw new IllegalArgumentException("two factual contentions have the id " + f.id());
      if (!factNumbers.add(f.number())) throw new IllegalArgumentException("two factual contentions are numbered " + f.number());
    }
    Set<String> denialIds = new HashSet<>();
    if (denials instanceof Denials.Some some) {
      for (Denial d : some.denials()) if (!denialIds.add(d.id().value())) throw new IllegalArgumentException("two denials have the id " + d.id());
    }
    sharedId(legalIds, "a legal contention", factIds, "a factual contention");
    sharedId(legalIds, "a legal contention", denialIds, "a denial");
    sharedId(factIds, "a factual contention", denialIds, "a denial");
    structureId(legalIds, "a legal contention");
    structureId(factIds, "a factual contention");
    structureId(denialIds, "a denial");
    for (SupportsLink l : links) {
      if (!legalIds.contains(l.legal().value())) throw new IllegalArgumentException("a link refers to the legal contention " + l.legal() + ", which the paper does not have");
      if (!factIds.contains(l.fact().value())) throw new IllegalArgumentException("a link refers to the factual contention " + l.fact() + ", which the paper does not have");
    }
    for (Reference r : references) {
      named(r.from(), legalIds, factIds);
      named(r.to(), legalIds, factIds);
    }
  }

  /** Refuses a reference to a contention that the paper does not have, of the kind that the reference says it is. */
  private static void named(ContentionRef contention, Set<String> legalIds, Set<String> factIds) {
    switch (contention) {
      case ContentionRef.Legal legal -> {
        if (!legalIds.contains(legal.id().value())) throw new IllegalArgumentException("a reference names the legal contention " + legal.id() + ", which the paper does not have");
      }
      case ContentionRef.Factual fact -> {
        if (!factIds.contains(fact.id().value())) throw new IllegalArgumentException("a reference names the factual contention " + fact.id() + ", which the paper does not have");
      }
    }
  }

  /** Refuses an id that two kinds of thing in the body both use, and names it: the smallest such id, so that the message does not depend on the order of a set. */
  private static void sharedId(Set<String> first, String firstKind, Set<String> second, String secondKind) {
    first.stream().filter(second::contains).sorted().findFirst().ifPresent(id -> {
      throw new IllegalArgumentException("the id " + id + " is used by " + firstKind + " and by " + secondKind + ": an id names one thing in a paper");
    });
  }

  /** Refuses an id that the structure of the document uses for a node of its own, and names it: the smallest such id, so that the message does not depend on the order of a set. */
  private static void structureId(Set<String> ids, String kind) {
    ids.stream().filter(StructureId::uses).sorted().findFirst().ifPresent(id -> {
      throw new IllegalArgumentException("the id " + id + " of " + kind + " is one that the structure of the document uses for a node of its own: a node has one id");
    });
  }

  /** The ids of the legal contentions, the factual contentions and the denials of the body: each names one thing. */
  public Set<String> ids() {
    Set<String> ids = new HashSet<>();
    legal.forEach(c -> ids.add(c.id().value()));
    facts.forEach(f -> ids.add(f.id().value()));
    if (denials instanceof Denials.Some some) some.denials().forEach(d -> ids.add(d.id().value()));
    return Set.copyOf(ids);
  }

  /**
   * The ids of the factual contentions that carry any of these topics: what a selection of the paper (an essay on demand) is made from. A contention that has
   * no topic carries none, so no topic selects it. It is a function of the body and of the topics, and of nothing else: it asks no store.
   */
  public Set<FactId> factsOnTopics(Set<String> topics) {
    Objects.requireNonNull(topics, "topics");
    return facts.stream().filter(f -> !Collections.disjoint(f.topics(), topics)).map(FactualContention::id).collect(Collectors.toUnmodifiableSet());
  }
}
