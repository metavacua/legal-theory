package io.github.metavacua.rule11.persistence.row;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.domain.regime.ImproperPurposeScope;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.regime.SourceStatus;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.support.Fixtures;

/** The way out, with no database: what the rows of a paper hold, the rows of a regime, and what the store cannot hold. */
class PaperToRowsTest {

  private final PaperToRows toRows = new PaperToRows(RegimeCatalogue.standard());

  @Test
  void theRowsOfASignedPaperHoldItsStateItsSignatureAndItsSignersInOrder() {
    PaperRows rows = toRows.paper(Fixtures.signed(Fixtures.everyKind()));
    assertEquals("SIGNED", rows.paper().state());
    assertEquals("VERIFIED", rows.paper().verification());
    assertEquals(List.of("ATTORNEY_OF_RECORD", "UNREPRESENTED_PARTY"), rows.signers().stream().map(SignerRow::kind).toList());
    assertEquals("2000-01-03", rows.signature().orElseThrow().signedOn());
    assertEquals("FRCP 11", rows.paper().regimeId());
  }

  @Test
  void theRowsOfAnUnsignedPaperHaveNoSignatureAndNoSigner() {
    PaperRows rows = toRows.paper(Fixtures.everyKind());
    assertEquals("UNSIGNED", rows.paper().state());
    assertEquals(Optional.empty(), rows.signature());
    assertEquals(List.of(), rows.signers());
  }

  @Test
  void theNoteOfProvenanceAndTheTopicsAreWrittenEmpty() {
    PaperRows rows = toRows.paper(Fixtures.everyKind());
    assertEquals("", rows.paper().provenanceNote());
    assertEquals(Set.of(""), Set.copyOf(rows.facts().stream().map(FactualContentionRow::topic).toList()));
  }

  @Test
  void aDetailThatIsNotStatedIsWrittenAsTheSentinel() {
    PaperRows rows = toRows.paper(Fixtures.everyKind());
    IdentificationRow log = rows.identifications().stream().filter(i -> i.what().equals("the fixture log")).findFirst().orElseThrow();
    assertEquals("not stated in the source", log.whyLikely());
    assertEquals("not stated in the source", log.plan());
    IdentificationRow report = rows.identifications().stream().filter(i -> i.what().equals("the fixture report")).findFirst().orElseThrow();
    assertEquals("the fixture expert has been retained", report.whyLikely());
    DenialIdentificationRow belief = rows.denialIdentifications().get(0);
    assertEquals("not stated in the source", belief.whyLikely());
  }

  @Test
  void theSourceOfAnAnticipatedContentionIsWrittenOnEveryOneOfItsIdentificationsAndNotOnTheOthers() {
    PaperRows rows = toRows.paper(Fixtures.everyKind());
    List<IdentificationRow> anticipated = rows.identifications().stream().filter(i -> i.factId().equals("FX-F2")).toList();
    assertEquals(2, anticipated.size());
    for (IdentificationRow row : anticipated) {
      assertEquals("position 6", row.sourceRef());
      assertEquals("evidence/fixture.md", row.sourceHref());
    }
    for (IdentificationRow row : rows.identifications().stream().filter(i -> !i.factId().equals("FX-F2")).toList()) {
      assertEquals("", row.sourceRef());
      assertEquals("", row.sourceHref());
    }
  }

  @Test
  void anItemOfEvidenceCitedTwiceIsOneRowAndTheDerivationBelongsToTheLink() {
    PaperRows rows = toRows.paper(PersistenceFixtures.unsigned("WA"));
    assertEquals(2, rows.evidence().size());
    assertEquals(2, rows.authorities().size());
    assertEquals(List.of("", "SELECT 1 (a placeholder query)"), rows.factEvidence().stream().map(FactEvidenceRow::derivation).toList());
    assertEquals(List.of("", ""), rows.denialEvidence().stream().map(DenialEvidenceRow::derivation).toList());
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
    assertEquals(new RegimeRow("FRCP 11", "ANY", 21, "PRIMARY_TEXT"), rows.regime());
    assertEquals(List.of("DISCLOSURE", "DISCOVERY_MOTION", "DISCOVERY_OBJECTION", "DISCOVERY_REQUEST", "DISCOVERY_RESPONSE"),
        rows.excluded().stream().map(RegimeExcludedCategoryRow::category).toList());
  }

  @Test
  void theRowsOfTheCalifornianRegimeSayThatItsWordingWasNotRead() {
    assertEquals(new RegimeRow("CCP 128.7", "PRIMARILY", 21, "SECONDARY_ONLY"), toRows.regime(new Ccp1287()).regime());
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
  void aRegimeWithoutASafeHarborIsRefusedBecauseTheStoreRecordsOneForEveryRegime() {
    UnstorablePaperException e = assertThrows(UnstorablePaperException.class, () -> toRows.regime("OTHER", new NoSafeHarbor()));
    assertTrue(e.getMessage().contains("has no safe harbor"), e.getMessage());
  }

  @Test
  void aSafeHarborThatIsNotANumberOfDaysIsRefused() {
    assertEquals(3 * 7, toRows.regime("OTHER", new SafeHarbor(Period.ofWeeks(3))).regime().safeHarborDays());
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
