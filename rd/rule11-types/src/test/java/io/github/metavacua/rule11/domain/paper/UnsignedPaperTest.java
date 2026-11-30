package io.github.metavacua.rule11.domain.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.factual.Identification;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.Affidavit;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.Verified;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * {@link UnsignedPaper} and {@link SignedPaper}: an unsigned paper can be signed with a signature that a person supplied, and only an unsigned paper can
 * be (the compile-time tests show that signing a signed paper does not compile); and an unsigned paper can be restricted to a selection of its factual
 * contentions, which keeps the facts, the legal contentions that rely on them, and the links between those.
 */
class UnsignedPaperTest {

  private static Signature signature(String digestOf) { return new Signature(Fixtures.signers(), LocalDate.of(2000, 1, 3), Sha256.of(digestOf)); }

  // ------------------------------------------------------------------------------------------------ sign

  @Test
  void signingGivesASignedPaperWithTheSameContentAndTheSignatureThatWasSupplied() {
    UnsignedPaper<Frcp11> unsigned = Fixtures.everyKind();
    Signature signature = signature("one");
    SignedPaper<Frcp11> signed = unsigned.sign(signature);
    assertEquals(unsigned.content(), signed.content());
    assertSame(signature, signed.signature());
    assertEquals(unsigned.id(), signed.id());
    assertEquals(unsigned.header(), signed.header());
    assertEquals(unsigned.body(), signed.body());
    assertEquals(unsigned.regime(), signed.regime());
  }

  @Test
  void signingDoesNotChangeTheUnsignedPaperAndTheSameUnsignedPaperCanBeSignedDifferently() {
    UnsignedPaper<Frcp11> unsigned = Fixtures.everyKind();
    UnsignedPaper<Frcp11> before = Fixtures.everyKind();
    SignedPaper<Frcp11> first = unsigned.sign(signature("one"));
    SignedPaper<Frcp11> second = unsigned.sign(signature("two"));
    assertEquals(before, unsigned);
    assertNotEquals(first, second);
    assertEquals(first.content(), second.content());
  }

  @Test
  void aSignedPaperNeedsASignatureAndAContent() {
    UnsignedPaper<Frcp11> unsigned = Fixtures.everyKind();
    assertThrows(NullPointerException.class, () -> unsigned.sign(null));
    assertThrows(NullPointerException.class, () -> new SignedPaper<>(unsigned.content(), null));
    assertThrows(NullPointerException.class, () -> new SignedPaper<Frcp11>(null, signature("one")));
  }

  @Test
  void aPaperHasAnIdAnIdentityAndARegimeWhicheverStateItIsIn() {
    UnsignedPaper<Frcp11> unsigned = Fixtures.everyKind();
    SignedPaper<Frcp11> signed = Fixtures.signed(unsigned);
    for (Paper<Frcp11> paper : List.<Paper<Frcp11>>of(unsigned, signed)) {
      assertEquals(new PaperId("FX1"), paper.id());
      assertEquals(unsigned.content().header(), paper.header());
      assertEquals(unsigned.content().body(), paper.body());
      assertEquals(new Frcp11(), paper.regime());
    }
  }

  @Test
  void aPaperIsOneOfExactlyTwoStates() {
    assertEquals(Set.of(UnsignedPaper.class, SignedPaper.class), Set.of(Paper.class.getPermittedSubclasses()));
    assertTrue(Paper.class.isSealed());
  }

  @Test
  void draftBuildsTheSamePaperAsTheConstructorsDo() {
    UnsignedPaper<Frcp11> paper = Fixtures.smallest();
    assertEquals(paper, new UnsignedPaper<>(new PaperContent<>(new Frcp11(), paper.header(), paper.body())));
    assertEquals(paper, UnsignedPaper.draft(new Frcp11(), paper.header(), paper.body()));
  }

  @Test
  void aPaperKeepsTheRegimeItWasPresentedUnder() {
    UnsignedPaper<Ccp1287> california = UnsignedPaper.draft(new Ccp1287(), Samples.header("S1", PaperCategory.PLEADING), Samples.emptyBody());
    assertEquals(new Ccp1287(), california.regime());
    assertNotEquals(Samples.pleading(Samples.emptyBody()).content(), california.content());
  }

  // ------------------------------------------------------------------------------------------------ restrictedTo

  private static LegalContention legal(String id, int number) {
    return Samples.legal(id, number, "Legal contention " + id + " (a placeholder).", new ExistingLaw(List.of(Samples.authority("AU-" + id, "A statute for " + id))));
  }

  private static FactualContention fact(String id, int number) {
    return Samples.fact(id, number, "Factual contention " + id + " (a placeholder).", new Anticipated(List.of(Identification.of(Samples.s("what " + id))), Optional.empty()));
  }

  /**
   * Three legal contentions and four factual ones. L1 relies on F1 and F2, L2 on F3, L3 on nothing; F4 is relied on by none. The paper has denials and is
   * verified, to show that a selection keeps those whole.
   */
  private static UnsignedPaper<Frcp11> paperWithLinks() {
    Body body = Samples.body(List.of(legal("L1", 1), legal("L2", 2), legal("L3", 3)), List.of(fact("F1", 1), fact("F2", 2), fact("F3", 3), fact("F4", 4)),
        new Denials.Some(List.of(Samples.denial("D1", "A denial (a placeholder).", new BeliefOrLackOfInformation(Samples.s("belief"))))),
        List.of(Samples.link("L1", "F1"), Samples.link("L1", "F2"), Samples.link("L2", "F3")),
        new Verified(new Affidavit("A. Declarant (a placeholder)", Samples.s("A declaration (a placeholder)."))));
    return Samples.pleading(body);
  }

  private static Set<FactId> facts(String... ids) { return Set.copyOf(Arrays.stream(ids).map(FactId::new).toList()); }

  private static List<String> factIds(UnsignedPaper<Frcp11> p) { return p.body().facts().stream().map(f -> f.id().value()).toList(); }

  private static List<String> legalIds(UnsignedPaper<Frcp11> p) { return p.body().legal().stream().map(c -> c.id().value()).toList(); }

  private static List<String> links(UnsignedPaper<Frcp11> p) { return p.body().links().stream().map(l -> l.legal() + "->" + l.fact()).toList(); }

  private static final PaperId NEW_ID = new PaperId("S2");
  private static final Statement NEW_TITLE = Statement.of("A selection (a placeholder)");

  @Test
  void aSelectionOfOneFactKeepsThatFactTheLegalContentionsThatRelyOnItAndTheirLinksToKeptFacts() {
    UnsignedPaper<Frcp11> selection = paperWithLinks().restrictedTo(NEW_ID, NEW_TITLE, facts("F1"));
    assertEquals(List.of("F1"), factIds(selection));
    assertEquals(List.of("L1"), legalIds(selection));
    assertEquals(List.of("L1->F1"), links(selection), "L1 also relies on F2, which is not kept, so that link goes");
  }

  @Test
  void aSelectionOfSeveralFactsKeepsTheLinksBetweenKeptContentionsInTheOriginalOrder() {
    UnsignedPaper<Frcp11> selection = paperWithLinks().restrictedTo(NEW_ID, NEW_TITLE, facts("F3", "F2"));
    assertEquals(List.of("F2", "F3"), factIds(selection), "the order of the paper, not the order of the set");
    assertEquals(List.of("L1", "L2"), legalIds(selection));
    assertEquals(List.of("L1->F2", "L2->F3"), links(selection));
  }

  @Test
  void aLegalContentionThatReliesOnNoFactIsNeverKept() {
    UnsignedPaper<Frcp11> everything = paperWithLinks().restrictedTo(NEW_ID, NEW_TITLE, facts("F1", "F2", "F3", "F4"));
    assertEquals(List.of("F1", "F2", "F3", "F4"), factIds(everything));
    assertEquals(List.of("L1", "L2"), legalIds(everything), "L3 relies on no fact, so no selection of facts reaches it");
    assertEquals(List.of("L1->F1", "L1->F2", "L2->F3"), links(everything));
  }

  @Test
  void aFactThatNoLegalContentionReliesOnIsKeptAloneWithoutLegalContentions() {
    UnsignedPaper<Frcp11> selection = paperWithLinks().restrictedTo(NEW_ID, NEW_TITLE, facts("F4"));
    assertEquals(List.of("F4"), factIds(selection));
    assertEquals(List.of(), legalIds(selection));
    assertEquals(List.of(), links(selection));
  }

  @Test
  void anEmptySelectionAndASelectionOfFactsThePaperDoesNotHaveKeepNoFactsAndNoLegalContentions() {
    for (Set<FactId> none : List.of(Set.<FactId>of(), facts("F9"), facts("F9", "F10"))) {
      UnsignedPaper<Frcp11> selection = paperWithLinks().restrictedTo(NEW_ID, NEW_TITLE, none);
      assertEquals(List.of(), factIds(selection), none.toString());
      assertEquals(List.of(), legalIds(selection), none.toString());
      assertEquals(List.of(), links(selection), none.toString());
    }
  }

  @Test
  void aSelectionOfAFactTheOriginalHasAndOneItDoesNotKeepsTheOnesItHas() {
    assertEquals(List.of("F1"), factIds(paperWithLinks().restrictedTo(NEW_ID, NEW_TITLE, facts("F1", "F9"))));
  }

  @Test
  void aSelectionHasItsOwnIdAndTitleAndEverythingElseOfTheHeaderOfTheOriginal() {
    UnsignedPaper<Frcp11> original = paperWithLinks();
    UnsignedPaper<Frcp11> selection = original.restrictedTo(NEW_ID, NEW_TITLE, facts("F1"));
    assertEquals(NEW_ID, selection.id());
    assertEquals(NEW_TITLE, selection.header().title());
    assertEquals(original.header().retitled(NEW_ID, NEW_TITLE), selection.header());
    assertEquals(original.header().category(), selection.header().category());
    assertEquals(original.header().court(), selection.header().court());
    assertEquals(original.header().matter(), selection.header().matter());
    assertEquals(original.header().proponent(), selection.header().proponent());
    assertEquals(original.header().date(), selection.header().date());
    assertEquals(original.regime(), selection.regime());
  }

  @Test
  void aSelectionKeepsTheSignersAccountOfTheInquiryAndTheTopicsOfTheFactsItKeeps() {
    Body base = paperWithLinks().body();
    Statement account = Samples.s("The signer read the record before presenting this paper (a placeholder).");
    FactualContention onTopics = new FactualContention(new FactId("F5"), 5, Samples.s("A fact with topics (a placeholder)."),
        new Anticipated(List.of(Identification.of(Samples.s("what F5"))), Optional.empty()), Set.of("record", "testing"));
    List<FactualContention> facts = new java.util.ArrayList<>(base.facts());
    facts.add(onTopics);
    UnsignedPaper<Frcp11> original = Samples.pleading(new Body(base.purpose(), base.legal(), facts, base.denials(), base.links(), base.verification(), Optional.of(account)));
    UnsignedPaper<Frcp11> selection = original.restrictedTo(NEW_ID, NEW_TITLE, original.body().factsOnTopics(Set.of("testing")));
    assertEquals(Optional.of(account), selection.body().inquiry());
    assertEquals(List.of("F5"), factIds(selection));
    assertEquals(Set.of("record", "testing"), selection.body().facts().get(0).topics());
  }

  @Test
  void aSelectionKeepsThePurposeTheDenialsAndTheVerificationWhole() {
    UnsignedPaper<Frcp11> original = paperWithLinks();
    UnsignedPaper<Frcp11> selection = original.restrictedTo(NEW_ID, NEW_TITLE, facts("F4"));
    assertEquals(original.body().purpose(), selection.body().purpose());
    assertEquals(original.body().denials(), selection.body().denials());
    assertEquals(original.body().verification(), selection.body().verification());
  }

  @Test
  void aSelectionDoesNotChangeTheOriginalAndTheKeptContentionsAreTheOriginalsOwn() {
    UnsignedPaper<Frcp11> original = paperWithLinks();
    UnsignedPaper<Frcp11> copy = paperWithLinks();
    UnsignedPaper<Frcp11> selection = original.restrictedTo(NEW_ID, NEW_TITLE, facts("F1", "F3"));
    assertEquals(copy, original);
    assertEquals(original.body().facts().get(0), selection.body().facts().get(0));
    assertEquals(original.body().legal().get(0), selection.body().legal().get(0));
  }

  @Test
  void aSelectionOfASelectionIsASelection() {
    UnsignedPaper<Frcp11> twice = paperWithLinks().restrictedTo(new PaperId("S2"), NEW_TITLE, facts("F1", "F2", "F3"))
        .restrictedTo(new PaperId("S3"), Statement.of("A selection of a selection (a placeholder)"), facts("F2"));
    assertEquals(List.of("F2"), factIds(twice));
    assertEquals(List.of("L1"), legalIds(twice));
    assertEquals(List.of("L1->F2"), links(twice));
    assertEquals(new PaperId("S3"), twice.id());
  }

  @Test
  void aSelectionOfEveryFactOfThePaperThatHasNoLinksHasNoLegalContentions() {
    UnsignedPaper<Frcp11> noLinks = Samples.pleading(Samples.body(List.of(legal("L1", 1)), List.of(fact("F1", 1)), new Denials.None(), List.of(), new io.github.metavacua.rule11.domain.signature.NotRequired()));
    UnsignedPaper<Frcp11> selection = noLinks.restrictedTo(NEW_ID, NEW_TITLE, facts("F1"));
    assertEquals(List.of("F1"), factIds(selection));
    assertEquals(List.of(), legalIds(selection), "the links decide what a selection contains: without a link, no legal contention is reached");
  }

  @Test
  void aSelectionNeedsAnIdATitleAndASetOfFacts() {
    UnsignedPaper<Frcp11> paper = paperWithLinks();
    assertThrows(NullPointerException.class, () -> paper.restrictedTo(null, NEW_TITLE, facts("F1")));
    assertThrows(NullPointerException.class, () -> paper.restrictedTo(NEW_ID, null, facts("F1")));
    assertThrows(NullPointerException.class, () -> paper.restrictedTo(NEW_ID, NEW_TITLE, null));
  }

  @Test
  void theFixturesOwnFactIdsSelectEveryFactAndKeepTheLegalContentionsThatAreLinked() {
    // The fixtures have no links, so a selection of all their facts keeps all facts and no legal contention.
    UnsignedPaper<Frcp11> paper = Fixtures.everyKind();
    UnsignedPaper<Frcp11> selection = paper.restrictedTo(new PaperId("FX2"), Statement.of("Everything (a placeholder)"), Fixtures.factIds(paper));
    assertEquals(paper.body().facts(), selection.body().facts());
    assertEquals(List.of(), selection.body().legal());
  }
}
