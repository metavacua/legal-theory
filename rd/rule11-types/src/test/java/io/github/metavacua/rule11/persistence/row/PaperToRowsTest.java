package io.github.metavacua.rule11.persistence.row;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.TestRegimes;
import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Frcp11AndCcp1287;
import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.domain.regime.ImproperPurposeScope;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.regime.SourceStatus;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;

/** The way out, with no database: what the rows of a paper hold, the rows of a regime, and what the store cannot hold. */
class PaperToRowsTest {

  private final PaperToRows toRows = new PaperToRows(RegimeCatalogue.standard());

  @Test
  void theRowsOfASignedPaperHoldItsStateItsSignatureAndItsSignersInOrder() {
    PaperRows rows = toRows.paper(PersistenceFixtures.signed("WS"));
    assertEquals("SIGNED", rows.paper().state());
    assertEquals("NOT_REQUIRED", rows.paper().verification());
    assertEquals(Optional.empty(), rows.affidavit());
    assertEquals(List.of("ATTORNEY_OF_RECORD", "UNREPRESENTED_PARTY"), rows.signers().stream().map(SignerRow::kind).toList());
    assertEquals("2000-01-03", rows.signature().orElseThrow().signedOn());
    assertEquals("FRCP 11", rows.paper().regimeId());
    assertEquals(Optional.of("This fixture denies no factual contention."), rows.paper().denialsStatement());
    assertEquals(List.of(), rows.denials());
  }

  @Test
  void theRowsOfAnUnsignedPaperHaveNoSignatureAndNoSignerAndHoldItsAffidavitAndItsDenials() {
    PaperRows rows = toRows.paper(PersistenceFixtures.unsigned("WU"));
    assertEquals("UNSIGNED", rows.paper().state());
    assertEquals(Optional.empty(), rows.signature());
    assertEquals(List.of(), rows.signers());
    assertEquals("VERIFIED", rows.paper().verification());
    assertEquals("A. Declarant (a placeholder)", rows.affidavit().orElseThrow().declarant());
    assertEquals(Optional.empty(), rows.paper().denialsStatement());
    assertEquals(List.of("WARRANTED_ON_EVIDENCE", "BELIEF_OR_LACK_OF_INFORMATION"), rows.denials().stream().map(DenialRow::basis).toList());
  }

  @Test
  void theSignersAccountOfTheInquiryIsWrittenAsItIsAndItsAbsenceIsAbsent() {
    assertEquals(Optional.of(PersistenceFixtures.INQUIRY.text()), toRows.paper(PersistenceFixtures.unsigned("WI")).paper().inquiryText());
    assertEquals(Optional.empty(), toRows.paper(PersistenceFixtures.signed("WJ")).paper().inquiryText());
  }

  @Test
  void theTopicsOfAContentionAreRowsOfTheirOwnInAFixedOrderAndAContentionWithNoneHasNoRow() {
    PaperRows rows = toRows.paper(PersistenceFixtures.unsigned("WN"));
    assertEquals(List.of(new FactTopicRow("WN-F1", "restraint"), new FactTopicRow("WN-F2", "disclosure"), new FactTopicRow("WN-F2", "evidence")), rows.factTopics());
    assertEquals(List.of(), toRows.paper(PersistenceFixtures.smallest("WM")).factTopics());
  }

  @Test
  void theReferencesOfAPaperAreRowsOfTheirOwnInTheOrderOfTheIdsThatTheyJoinAndAPaperThatHasNoneHasNoRow() {
    PaperRows rows = toRows.paper(PersistenceFixtures.rich());
    assertEquals(List.of(new ReferenceRow("RICH", "RICH-F2", "RICH-F1"), new ReferenceRow("RICH", "RICH-F3", "RICH-L2"), new ReferenceRow("RICH", "RICH-L1", "RICH-F3"),
        new ReferenceRow("RICH", "RICH-L2", "RICH-L1")), rows.references(), "a legal contention and a factual one each name either kind, and a set has no order of its own");
    assertEquals(List.of(new ReferenceRow("WR", "WR-F2", "WR-F1"), new ReferenceRow("WR", "WR-F3", "WR-F1")), toRows.paper(PersistenceFixtures.unsigned("WR")).references());
    assertEquals(List.of(), toRows.paper(PersistenceFixtures.smallest("WM")).references());
  }

  private static IdentificationRow identificationOf(PaperRows rows, String factId) {
    return rows.identifications().stream().filter(i -> i.factId().equals(factId)).findFirst().orElseThrow();
  }

  @Test
  void aDetailThatIsNotStatedIsAbsentAndAStatedOneIsItsText() {
    PaperRows rows = toRows.paper(PersistenceFixtures.unsigned("WD"));
    IdentificationRow nothingMore = identificationOf(rows, "WD-F3");
    assertEquals(Optional.empty(), nothingMore.what());
    assertEquals(Optional.empty(), nothingMore.whyLikely());
    assertEquals(Optional.empty(), nothingMore.plan());
    IdentificationRow report = identificationOf(rows, "WD-F2");
    assertEquals(Optional.of("the fixture report"), report.what());
    assertEquals(Optional.of("an expert is retained"), report.whyLikely());
    assertEquals(Optional.of("a report is requested"), report.plan());
    DenialIdentificationRow belief = rows.denialIdentifications().get(0);
    assertEquals("the fixture cannot know the second allegation", belief.what());
  }

  @Test
  void aContentionThatIsSpeciallyIdentifiedIsOneRowWithItsSourceAndAContentionThatHasEvidenceHasNone() {
    PaperRows rows = toRows.paper(PersistenceFixtures.unsigned("WA"));
    assertEquals(List.of("WA-F2", "WA-F3"), rows.identifications().stream().map(IdentificationRow::factId).toList(), "one row for each anticipated contention, and none for the evidenced one");
    IdentificationRow withSource = identificationOf(rows, "WA-F2");
    assertEquals(Optional.of("position 6"), withSource.sourceRef());
    assertEquals(Optional.of(URI.create("evidence/fixture.md")), withSource.sourceHref());
    IdentificationRow withoutSource = identificationOf(rows, "WA-F3");
    assertEquals(Optional.empty(), withoutSource.sourceRef());
    assertEquals(Optional.empty(), withoutSource.sourceHref());
  }

  @Test
  void anItemOfEvidenceCitedTwiceIsOneRowAndTheDerivationBelongsToTheLink() {
    PaperRows rows = toRows.paper(PersistenceFixtures.unsigned("WA"));
    assertEquals(2, rows.evidence().size());
    assertEquals(2, rows.authorities().size());
    assertEquals(List.of(Optional.empty(), Optional.of("SELECT 1 (a placeholder query)")), rows.factEvidence().stream().map(FactEvidenceRow::derivation).toList());
    assertEquals(List.of(Optional.empty(), Optional.empty()), rows.denialEvidence().stream().map(DenialEvidenceRow::derivation).toList());
    assertEquals(List.of(Optional.empty(), Optional.of("table responses")), rows.evidence().stream().map(EvidenceRow::locator).toList());
    assertEquals(Optional.of("a".repeat(64)), rows.evidence().get(1).sha256());
    assertEquals(1, rows.evidence().get(1).heldInRepository());
    assertEquals(0, rows.evidence().get(0).heldInRepository());
  }

  @Test
  void theAuthoritiesOfAWarrantAreWrittenUnderTheNumberOfThatWarrantInTheOrderTheyAreCited() {
    PaperRows rows = toRows.paper(PersistenceFixtures.unsigned("WB"));
    assertEquals(List.of("EXISTING_LAW", "ARGUMENT", "ARGUMENT"), rows.warrants().stream().map(WarrantRow::kind).toList());
    assertEquals(List.of(1L, 1L, 2L), rows.warrantAuthorities().stream().map(WarrantAuthorityRow::warrantId).toList());
    assertEquals(List.of("AU-PF1", "AU-PF2", "AU-PF2"), rows.warrantAuthorities().stream().map(WarrantAuthorityRow::authorityId).toList());
  }

  @Test
  void aPaperWhoseContentionsAreNotInTheOrderOfTheirNumbersIsWrittenInTheOrderOfItsLists() {
    var paper = PersistenceFixtures.unsigned("WC");
    var body = paper.body();
    var reversed = new io.github.metavacua.rule11.domain.paper.Body(body.purpose(), body.legal().reversed(), body.facts(), body.denials(), body.links(), body.verification());
    PaperRows rows = toRows.paper(io.github.metavacua.rule11.domain.paper.UnsignedPaper.draft(new Frcp11(), paper.header(), reversed));
    assertEquals(List.of("WC-L2", "WC-L1"), rows.legal().stream().map(LegalContentionRow::id).toList());
    assertEquals(List.of(2, 1), rows.legal().stream().map(LegalContentionRow::seq).toList());
  }

  // ------------------------------------------------------------------------------------------------ the rows of a regime

  @Test
  void theRowsOfRule11AreTheRowsTheScopeTriggersRead() {
    RegimeRows rows = toRows.regime(new Frcp11());
    assertEquals(new RegimeRow("FRCP 11", "ANY", OptionalInt.of(21), "PRIMARY_TEXT"), rows.regime());
    assertEquals(List.of("DISCLOSURE", "DISCOVERY_MOTION", "DISCOVERY_OBJECTION", "DISCOVERY_REQUEST", "DISCOVERY_RESPONSE"),
        rows.excluded().stream().map(RegimeExcludedCategoryRow::category).toList());
  }

  @Test
  void theRowsOfTheCalifornianRegimeSayThatItsWordingWasNotRead() {
    assertEquals(new RegimeRow("CCP 128.7", "PRIMARILY", OptionalInt.of(21), "SECONDARY_ONLY"), toRows.regime(new Ccp1287()).regime());
  }

  @Test
  void theRowsOfTheRegimeThatBothRulesBindAreTheStricterScopeTheUnionOfTheExclusionsTheLessReadWordingAndTheLongerHarbor() {
    RegimeRows rows = toRows.regime(new Frcp11AndCcp1287());
    assertEquals(new RegimeRow("FRCP 11 + CCP 128.7", "ANY", OptionalInt.of(21), "SECONDARY_ONLY"), rows.regime());
    assertEquals(List.of("DISCLOSURE", "DISCOVERY_MOTION", "DISCOVERY_OBJECTION", "DISCOVERY_REQUEST", "DISCOVERY_RESPONSE"),
        rows.excluded().stream().map(RegimeExcludedCategoryRow::category).toList());
  }

  private record NoSafeHarbor() implements Regime {
    @Override public String citation() { return "a regime without a safe harbor"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { return Set.of(); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.SECONDARY_ONLY; }
  }

  private record SafeHarbor(Period safeHarbor) implements HasSafeHarbor {
    @Override public String citation() { return "a regime with a safe harbor"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.PRIMARILY; }
    @Override public Set<PaperCategory> excludedCategories() { return Set.of(PaperCategory.DISCLOSURE); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
  }

  @Test
  void aRegimeWithoutASafeHarborIsStoredWithoutOneAndItsOtherValuesAreItsOwn() {
    RegimeRows rows = toRows.regime("OTHER", new NoSafeHarbor());
    assertEquals(new RegimeRow("OTHER", "ANY", OptionalInt.empty(), "SECONDARY_ONLY"), rows.regime());
    assertEquals(List.of(), rows.excluded());
    assertEquals(OptionalInt.empty(), toRows.regime("PLAIN", new TestRegimes.Plain()).regime().safeHarborDays());
    assertEquals(OptionalInt.empty(), toRows.regime("RULE", new TestRegimes.ExcludesNothing()).regime().safeHarborDays(), "a Rule 11 regime may lack a safe harbor");
  }

  @Test
  void aSafeHarborThatIsNotANumberOfDaysIsRefused() {
    assertEquals(OptionalInt.of(3 * 7), toRows.regime("OTHER", new SafeHarbor(Period.ofWeeks(3))).regime().safeHarborDays());
    for (Period period : List.of(Period.ofMonths(1), Period.ofYears(1), Period.ZERO, Period.ofDays(-1))) {
      UnstorablePaperException e = assertThrows(UnstorablePaperException.class, () -> toRows.regime("OTHER", new SafeHarbor(period)));
      assertTrue(e.getMessage().contains("not a number of days"), e.getMessage());
    }
  }

  @Test
  void aRegimeThatTheCatalogueDoesNotKnowIsRefused() {
    UnstorablePaperException e = assertThrows(UnstorablePaperException.class, () -> toRows.regime(new SafeHarbor(Period.ofDays(21))));
    assertTrue(e.getMessage().contains("does not know"), e.getMessage());
  }
}
