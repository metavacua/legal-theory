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
import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.signature.Verification;
import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * What a paper represents to the court, under Rule 11(b): its purpose, its legal contentions, its factual contentions, its denials; and whether
 * it is verified. Identifiers and numbers are unique within the body, and a link refers to contentions that the body has.
 *
 * @param inquiry the signer's own account of the inquiry that was made before the paper was presented, if the signer gives one: the certification is "formed
 *                after an inquiry reasonable under the circumstances". The model holds the account and does not weigh it; whether the inquiry was reasonable is for a reader
 */
@Provision({B_1_PURPOSE, B_2_CONTENTIONS, B_3_CONTENTIONS, B_4_DENIALS, A_S3, B_LEAD_INQUIRY})
public record Body(PurposeStatement purpose, List<LegalContention> legal, List<FactualContention> facts, Denials denials,
                   List<SupportsLink> links, Verification verification, Optional<Statement> inquiry) {

  /** A body whose signer gives no account of the inquiry. */
  public Body(PurposeStatement purpose, List<LegalContention> legal, List<FactualContention> facts, Denials denials, List<SupportsLink> links, Verification verification) {
    this(purpose, legal, facts, denials, links, verification, Optional.empty());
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

    Set<ContentionId> legalIds = new HashSet<>();
    Set<Integer> legalNumbers = new HashSet<>();
    for (LegalContention c : legal) {
      if (!legalIds.add(c.id())) throw new IllegalArgumentException("two legal contentions have the id " + c.id());
      if (!legalNumbers.add(c.number())) throw new IllegalArgumentException("two legal contentions are numbered " + c.number());
    }
    Set<FactId> factIds = new HashSet<>();
    Set<Integer> factNumbers = new HashSet<>();
    for (FactualContention f : facts) {
      if (!factIds.add(f.id())) throw new IllegalArgumentException("two factual contentions have the id " + f.id());
      if (!factNumbers.add(f.number())) throw new IllegalArgumentException("two factual contentions are numbered " + f.number());
    }
    if (denials instanceof Denials.Some some) {
      Set<DenialId> denialIds = new HashSet<>();
      for (Denial d : some.denials()) if (!denialIds.add(d.id())) throw new IllegalArgumentException("two denials have the id " + d.id());
    }
    for (SupportsLink l : links) {
      if (!legalIds.contains(l.legal())) throw new IllegalArgumentException("a link refers to the legal contention " + l.legal() + ", which the paper does not have");
      if (!factIds.contains(l.fact())) throw new IllegalArgumentException("a link refers to the factual contention " + l.fact() + ", which the paper does not have");
    }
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
