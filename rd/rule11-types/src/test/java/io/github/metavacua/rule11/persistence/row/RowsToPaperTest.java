package io.github.metavacua.rule11.persistence.row;

import static io.github.metavacua.rule11.persistence.row.RowsEdit.change;
import static io.github.metavacua.rule11.persistence.row.RowsEdit.with;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.TestRegimes;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.paper.ContentionRef;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.Reference;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The way in, with no database: rows that are a paper become the paper, and each way that rows can fail to be one is refused with a message that says which. Each
 * refusal is applied to rows that load, and changes one thing, so that the refusal can only be that thing's.
 */
class RowsToPaperTest {

  private static final RegimeCatalogue CATALOGUE = RegimeCatalogue.standard();
  private final PaperToRows toRows = new PaperToRows(CATALOGUE);
  private final RowsToPaper toPaper = new RowsToPaper(CATALOGUE);

  /** Rows of an unsigned paper that is verified, lists denials of both bases, and has every kind of support. */
  private RowsEdit unsigned() {
    return RowsEdit.of(toRows.paper(PersistenceFixtures.unsigned("RA")));
  }

  /** Rows of a signed paper that is not verified and states that it denies nothing. */
  private RowsEdit signed() {
    return RowsEdit.of(toRows.paper(PersistenceFixtures.signed("RB")));
  }

  private void refused(RowsEdit edit, String mentions) {
    CorruptStoreException e = assertThrows(CorruptStoreException.class, () -> toPaper.paper(edit.rows()));
    assertTrue(e.getMessage().contains(mentions), () -> "the message should mention '" + mentions + "' but is: " + e.getMessage());
  }

  private void refusedUnsigned(Consumer<RowsEdit> change, String mentions) {
    RowsEdit edit = unsigned();
    change.accept(edit);
    refused(edit, mentions);
  }

  private void refusedSigned(Consumer<RowsEdit> change, String mentions) {
    RowsEdit edit = signed();
    change.accept(edit);
    refused(edit, mentions);
  }

  // ------------------------------------------------------------------------------------------------ the positive twins

  @Test
  void rowsThatAreAnUnsignedPaperBecomeIt() {
    UnsignedPaper<Frcp11> paper = PersistenceFixtures.unsigned("RA");
    Paper<? extends Regime> loaded = toPaper.paper(unsigned().rows());
    assertEquals(paper, loaded);
    assertInstanceOf(UnsignedPaper.class, loaded);
  }

  @Test
  void rowsThatAreASignedPaperBecomeIt() {
    SignedPaper<Frcp11> paper = PersistenceFixtures.signed("RB");
    Paper<? extends Regime> loaded = toPaper.paper(signed().rows());
    assertEquals(paper, loaded);
    assertInstanceOf(SignedPaper.class, loaded);
  }

  @Test
  void theFixturesOfTheModelCrossTheBoundaryAndComeBackEqual() {
    List<Paper<Frcp11>> papers = List.of(Fixtures.everyKind(), Fixtures.signed(Fixtures.everyKind()), Fixtures.smallest(), PersistenceFixtures.rich());
    for (Paper<Frcp11> paper : papers) assertEquals(paper, toPaper.paper(toRows.paper(paper)), "paper " + paper.id());
  }

  @Test
  void theTopicRowsOfAContentionAreItsTopics() {
    RowsEdit edit = unsigned();
    assertEquals(List.of("restraint", "disclosure", "evidence"), edit.factTopics.stream().map(FactTopicRow::topic).toList());
    edit.factTopics.add(new FactTopicRow("RA-F3", "a third subject"));
    Paper<? extends Regime> loaded = toPaper.paper(edit.rows());
    assertEquals(Set.of("restraint"), loaded.body().facts().get(0).topics());
    assertEquals(Set.of("disclosure", "evidence"), loaded.body().facts().get(1).topics());
    assertEquals(Set.of("a third subject"), loaded.body().facts().get(2).topics());
  }

  @Test
  void theInquiryTextIsTheSignersAccountOfTheInquiryAndAnAbsentOneIsNone() {
    assertEquals(Optional.of(PersistenceFixtures.INQUIRY), toPaper.paper(unsigned().rows()).body().inquiry());
    assertEquals(Optional.empty(), toPaper.paper(signed().rows()).body().inquiry());
    RowsEdit edit = unsigned();
    edit.paper = with(edit.paper, "inquiryText", Optional.empty());
    assertEquals(Optional.empty(), toPaper.paper(edit.rows()).body().inquiry());
  }

  @Test
  void anInquiryThatSaysNothingIsRefused() {
    refusedUnsigned(e -> e.paper = with(e.paper, "inquiryText", Optional.of("  ")), "paper.inquiry_text");
    refusedUnsigned(e -> e.paper = with(e.paper, "inquiryText", Optional.of("")), "paper.inquiry_text");
  }

  @Test
  void aTopicThatSaysNothingIsRefusedAtTheContentionThatHasIt() {
    refusedUnsigned(e -> change(e.factTopics, 0, r -> with(r, "topic", "  ")), "factual contention RA-F1");
    refusedUnsigned(e -> change(e.factTopics, 0, r -> with(r, "topic", "")), "a topic must not be blank");
  }

  // ------------------------------------------------------------------------------------------------ what is absent is absent

  @Test
  void aDetailThatTheRowsDoNotHaveIsAbsentAndAnyTextIsStatedAndNoTextIsASentinel() {
    RowsEdit edit = unsigned();
    // the third contention is the one that the fixture states nothing for
    IdentificationRow stated = edit.identifications.stream().filter(r -> r.factId().equals("RA-F3")).findFirst().orElseThrow();
    assertEquals(Optional.empty(), stated.what());
    assertEquals(Optional.empty(), stated.whyLikely());
    assertEquals(Optional.empty(), stated.plan());

    change(edit.identifications, edit.identifications.indexOf(stated), row -> with(with(row, "whyLikely", Optional.of("because it was seen")), "plan", Optional.of("not stated in the source")));
    Anticipated anticipated = (Anticipated) toPaper.paper(edit.rows()).body().facts().get(2).support();
    assertEquals(Optional.empty(), anticipated.what());
    assertEquals(Optional.of(io.github.metavacua.rule11.shared.Statement.of("because it was seen")), anticipated.whyLikely());
    assertEquals(Optional.of(io.github.metavacua.rule11.shared.Statement.of("not stated in the source")), anticipated.plan(), "those words are a statement like any other");
  }

  @Test
  void aDenialIdentificationIsReadAsTheStatementOfWhatTheDenialIsBasedOn() {
    Paper<? extends Regime> loaded = toPaper.paper(unsigned().rows());
    Denials.Some denials = (Denials.Some) loaded.body().denials();
    BeliefOrLackOfInformation belief = (BeliefOrLackOfInformation) denials.denials().get(1).basis();
    assertEquals(io.github.metavacua.rule11.shared.Statement.of("the fixture cannot know the second allegation"), belief.identification());
  }

  // ------------------------------------------------------------------------------------------------ a column that names an alternative names none

  @Test
  void aStateThatIsNeitherUnsignedNorSignedIsRefused() {
    refusedUnsigned(e -> e.paper = with(e.paper, "state", "PENDING"), "paper.state is 'PENDING', which is neither UNSIGNED nor SIGNED");
  }

  @Test
  void aVerificationThatIsNeitherNotRequiredNorVerifiedIsRefused() {
    refusedUnsigned(e -> e.paper = with(e.paper, "verification", "MAYBE"), "paper.verification is 'MAYBE'");
  }

  @Test
  void aSignerThatIsNeitherAnAttorneyNorAnUnrepresentedPartyIsRefused() {
    refusedSigned(e -> change(e.signers, 0, r -> with(r, "kind", "JUDGE")), "signer.kind is 'JUDGE'");
  }

  @Test
  void aWarrantThatIsNeitherExistingLawNorAnArgumentIsRefused() {
    refusedUnsigned(e -> change(e.warrants, 0, r -> with(r, "kind", "OPINION")), "warrant.kind is 'OPINION'");
  }

  @Test
  void aDenialThatIsNeitherWarrantedNorBasedOnBeliefIsRefused() {
    refusedUnsigned(e -> change(e.denials, 0, r -> with(r, "basis", "GUESS")), "denial.basis is 'GUESS'");
  }

  @Test
  void aValueOfAVocabularyThatTheModelDoesNotHaveIsRefusedWithTheColumnAndTheValue() {
    refusedUnsigned(e -> e.paper = with(e.paper, "category", "PLAIDING"), "paper.category is 'PLAIDING'");
    refusedUnsigned(e -> change(e.legal, 0, r -> with(r, "kind", "PLAINTIFF")), "legal_contention.kind is 'PLAINTIFF'");
    refusedUnsigned(e -> change(e.warrants, 1, r -> with(r, "mode", Optional.of("ABOLISH"))), "warrant.mode is 'ABOLISH'");
    refusedUnsigned(e -> change(e.authorities, 0, r -> with(r, "kind", "HEARSAY")), "authority.kind is 'HEARSAY'");
    refusedUnsigned(e -> change(e.evidence, 0, r -> with(r, "kind", "RUMOUR")), "evidence.kind is 'RUMOUR'");
    refusedUnsigned(e -> change(e.edges, 0, r -> with(r, "basis", "HUNCH")), "supports_edge.basis is 'HUNCH'");
  }

  @Test
  void aRegimeThatTheCatalogueDoesNotKnowIsRefused() {
    refusedUnsigned(e -> e.paper = with(e.paper, "regimeId", "FRCP 12"), "the regime 'FRCP 12', which the catalogue does not know");
  }

  // ------------------------------------------------------------------------------------------------ the state of the paper and its rows agree

  @Test
  void aSignedPaperWithoutASignatureIsRefused() {
    refusedSigned(e -> e.signature = Optional.empty(), "SIGNED and has no signature");
  }

  @Test
  void aSignedPaperWithoutASignerIsRefused() {
    refusedSigned(e -> e.signers.clear(), "SIGNED and has no signer");
  }

  @Test
  void anUnsignedPaperWithASignatureIsRefusedNotLoadedWithoutIt() {
    refusedUnsigned(e -> e.signature = Optional.of(new SignatureRow("RA", "2000-01-03", "a".repeat(64))), "UNSIGNED and has a signature or a signer");
  }

  @Test
  void anUnsignedPaperWithASignerIsRefusedNotLoadedWithoutIt() {
    refusedUnsigned(e -> e.signers.add(new SignerRow(0, "RA", "ATTORNEY_OF_RECORD", "A. Fixture", "an address", "a@example.invalid", "1")), "UNSIGNED and has a signature or a signer");
  }

  @Test
  void aVerifiedPaperWithoutAnAffidavitIsRefused() {
    refusedUnsigned(e -> e.affidavit = Optional.empty(), "VERIFIED and has no affidavit");
  }

  @Test
  void anAffidavitForAPaperThatIsNotVerifiedIsRefusedNotLoadedWithoutIt() {
    refusedUnsigned(e -> e.paper = with(e.paper, "verification", "NOT_REQUIRED"), "NOT_REQUIRED to be verified and has an affidavit");
  }

  @Test
  void aPaperThatStatesThatItDeniesNothingAndListsDenialsIsRefused() {
    refusedUnsigned(e -> e.paper = with(e.paper, "denialsStatement", Optional.of("This paper denies nothing.")), "states that it denies nothing and also lists denials");
  }

  // ------------------------------------------------------------------------------------------------ Rule 11(b): at least one, exactly one

  @Test
  void aLegalContentionWithoutAWarrantIsRefused() {
    refusedUnsigned(e -> e.warrants.removeIf(w -> w.legalContentionId().equals("RA-L2")), "legal contention RA-L2");
    refusedUnsigned(e -> e.warrants.removeIf(w -> w.legalContentionId().equals("RA-L2")), "it has no warrant");
  }

  @Test
  void anExistingLawWarrantWithoutAnAuthorityIsRefused() {
    refusedUnsigned(e -> e.warrantAuthorities.removeIf(a -> a.warrantId() == 1), "a warrant of existing law cites no authority");
  }

  @Test
  void anExistingLawWarrantThatHasAnArgumentIsRefusedNotLoadedWithoutIt() {
    refusedUnsigned(e -> change(e.warrants, 0, r -> with(r, "argument", Optional.of("an argument"))), "a warrant of existing law has a mode or an argument");
    refusedUnsigned(e -> change(e.warrants, 0, r -> with(r, "mode", Optional.of("EXTEND"))), "a warrant of existing law has a mode or an argument");
  }

  @Test
  void anArgumentWarrantWithoutAModeOrAnArgumentIsRefused() {
    refusedUnsigned(e -> change(e.warrants, 1, r -> with(r, "mode", Optional.empty())), "an argument has no mode");
    refusedUnsigned(e -> change(e.warrants, 1, r -> with(r, "argument", Optional.empty())), "an argument has no statement");
  }

  @Test
  void aFactualContentionWithNeitherEvidenceNorAnIdentificationIsRefused() {
    refusedUnsigned(e -> e.identifications.removeIf(i -> i.factId().equals("RA-F3")), "it has neither evidence nor an identification");
  }

  @Test
  void aWarrantedDenialWithoutEvidenceIsRefused() {
    refusedUnsigned(e -> e.denialEvidence.removeIf(d -> d.denialId().equals("RA-D1")), "a denial warranted on the evidence cites no evidence");
  }

  @Test
  void aWarrantedDenialThatHasAnIdentificationAsWellIsRefused() {
    refusedUnsigned(e -> e.denialIdentifications.add(new DenialIdentificationRow("RA-D1", "something")), "has an identification as well");
  }

  @Test
  void aDenialBasedOnBeliefWithoutAnIdentificationIsRefused() {
    refusedUnsigned(e -> e.denialIdentifications.clear(), "has 0 identifications, not one");
  }

  @Test
  void aDenialBasedOnBeliefThatCitesEvidenceAsWellIsRefused() {
    refusedUnsigned(e -> e.denialEvidence.add(new DenialEvidenceRow("RA-D2", "EV-PF1", Optional.empty())), "cites evidence as well");
  }

  // ------------------------------------------------------------------------------------------------ the model has one source for an anticipated contention

  @Test
  void aContentionThatIsIdentifiedTwiceIsRefused() {
    refusedUnsigned(e -> e.identifications.add(new IdentificationRow("RA-F2", Optional.of("a second identification"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())),
        "it has 2 identifications, and a contention is specifically so identified once");
  }

  @Test
  void aContentionThatHasEvidenceAndIsSpeciallyIdentifiedIsRefusedNotDropped() {
    refusedUnsigned(e -> e.identifications.add(new IdentificationRow("RA-F1", Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())),
        "it has evidence and is specifically so identified: a contention has evidentiary support or is identified, not both");
  }

  @Test
  void aLinkWithoutTheLabelOfItsSourceIsRefused() {
    refusedUnsigned(e -> change(e.identifications, indexOfFact(e, "RA-F3", 0), r -> with(r, "sourceHref", Optional.of(URI.create("evidence/x.md")))), "has a link and no source");
  }

  private static int indexOfFact(RowsEdit edit, String factId, int nth) {
    int seen = 0;
    for (int i = 0; i < edit.identifications.size(); i++)
      if (edit.identifications.get(i).factId().equals(factId) && seen++ == nth) return i;
    throw new IllegalArgumentException("no identification " + nth + " of " + factId);
  }

  // ------------------------------------------------------------------------------------------------ a row refers to a row that is not there

  @Test
  void anAuthorityThatTheStoreDoesNotHaveIsRefused() {
    refusedUnsigned(e -> change(e.warrantAuthorities, 0, r -> with(r, "authorityId", "AU-GONE")), "the authority 'AU-GONE', which the store does not have");
  }

  @Test
  void anItemOfEvidenceThatTheStoreDoesNotHaveIsRefused() {
    refusedUnsigned(e -> change(e.factEvidence, 0, r -> with(r, "evidenceId", "EV-GONE")), "the evidence 'EV-GONE', which the store does not have");
    refusedUnsigned(e -> change(e.denialEvidence, 0, r -> with(r, "evidenceId", "EV-GONE")), "the evidence 'EV-GONE', which the store does not have");
  }

  @Test
  void aLinkToAContentionThatThePaperDoesNotHaveIsRefused() {
    refusedUnsigned(e -> change(e.edges, 0, r -> with(r, "factId", "RA-F9")), "RA-F9");
    refusedUnsigned(e -> change(e.edges, 0, r -> with(r, "legalId", "RA-L9")), "RA-L9");
  }

  // ------------------------------------------------------------------------------------------------ the references between contentions

  private static Reference named(ContentionRef from, ContentionRef to) {
    return new Reference(from, to);
  }

  @Test
  void theReferenceRowsOfAPaperAreTheReferencesBetweenItsContentionsAndTheContentionsSayWhichKindEachEndIs() {
    RowsEdit edit = unsigned();
    assertEquals(List.of(List.of("RA-F2", "RA-F1"), List.of("RA-F3", "RA-F1")), edit.references.stream().map(r -> List.of(r.fromId(), r.toId())).toList());
    edit.references.add(new ReferenceRow("RA", "RA-L2", "RA-L1"));    // a legal contention names a legal one
    edit.references.add(new ReferenceRow("RA", "RA-L1", "RA-F3"));    // a legal contention names a factual one
    edit.references.add(new ReferenceRow("RA", "RA-F1", "RA-L2"));    // a factual contention names a legal one
    Set<Reference> loaded = toPaper.paper(edit.rows()).body().references();
    assertEquals(Set.of(named(new ContentionRef.Factual(new FactId("RA-F2")), new ContentionRef.Factual(new FactId("RA-F1"))),
        named(new ContentionRef.Factual(new FactId("RA-F3")), new ContentionRef.Factual(new FactId("RA-F1"))),
        named(new ContentionRef.Legal(new ContentionId("RA-L2")), new ContentionRef.Legal(new ContentionId("RA-L1"))),
        named(new ContentionRef.Legal(new ContentionId("RA-L1")), new ContentionRef.Factual(new FactId("RA-F3"))),
        named(new ContentionRef.Factual(new FactId("RA-F1")), new ContentionRef.Legal(new ContentionId("RA-L2")))), loaded);
  }

  @Test
  void aPaperWhoseRowsHaveNoReferenceHasNone() {
    RowsEdit edit = unsigned();
    edit.references.clear();
    assertEquals(Set.of(), toPaper.paper(edit.rows()).body().references());
  }

  @Test
  void aReferenceToAContentionThatThePaperDoesNotHaveIsRefused() {
    refusedUnsigned(e -> change(e.references, 0, r -> with(r, "toId", "RA-F9")), "RA-F9");
    refusedUnsigned(e -> change(e.references, 0, r -> with(r, "fromId", "RA-L9")), "RA-L9");
    refusedUnsigned(e -> change(e.references, 0, r -> with(r, "toId", "RA-D1")), "the contention 'RA-D1', which the paper does not have");   // the id of a denial: it is not a contention
  }

  @Test
  void aContentionThatNamesItselfIsRefusedNotLoadedWithoutIt() {
    refusedUnsigned(e -> change(e.references, 0, r -> with(r, "toId", r.fromId())), "a contention does not name itself");
  }

  @Test
  void aReferenceThatIsInTheRowsTwiceIsRefusedNotMerged() {
    refusedUnsigned(e -> e.references.add(e.references.get(0)), "twice");
  }

  // ------------------------------------------------------------------------------------------------ the constructors of the model

  @Test
  void twoContentionsWithOneNumberOrOneIdAreRefused() {
    refusedUnsigned(e -> change(e.legal, 1, r -> with(r, "seq", 1)), "two legal contentions are numbered 1");
    refusedUnsigned(e -> change(e.facts, 1, r -> with(r, "seq", 1)), "two factual contentions are numbered 1");
    refusedUnsigned(e -> e.denials.add(e.denials.get(0)), "two denials have the id RA-D1");
  }

  @Test
  void aContentionNumberedBelowOneIsRefused() {
    refusedUnsigned(e -> change(e.legal, 0, r -> with(r, "seq", 0)), "numbered from 1");
  }

  @Test
  void blankTextIsRefusedWithTheColumnItIsIn() {
    refusedUnsigned(e -> change(e.legal, 0, r -> with(r, "text", "   ")), "legal_contention.text");
    refusedUnsigned(e -> change(e.legal, 0, r -> with(r, "heading", Optional.of("  "))), "legal_contention.heading");
    refusedUnsigned(e -> change(e.facts, 0, r -> with(r, "text", "")), "factual_contention.text");
    refusedUnsigned(e -> e.paper = with(e.paper, "title", " "), "paper.title");
    refusedUnsigned(e -> change(e.denials, 0, r -> with(r, "denies", " ")), "denial.denies");
    refusedUnsigned(e -> change(e.identifications, 0, r -> with(r, "what", Optional.of("\t"))), "identification.what");
  }

  @Test
  void textThatXmlCannotCarryIsKeptLikeAnyText() {
    // Text is text: the model does not refuse a character that XML 1.0 forbids, and the XML renderers refuse it when they write (see XmlCharactersTest).
    RowsEdit edit = unsigned();
    change(edit.legal, 0, r -> with(r, "text", "a claim\u0001"));
    Paper<? extends Regime> loaded = toPaper.paper(edit.rows());
    assertEquals("a claim\u0001", loaded.body().legal().get(0).text().text());
  }

  @Test
  void aDateThatIsNotADateIsRefused() {
    refusedUnsigned(e -> e.paper = with(e.paper, "docDate", "2000-02-30"), "paper.doc_date is '2000-02-30'");
    refusedUnsigned(e -> change(e.evidence, 0, r -> with(r, "retrieved", Optional.of("yesterday"))), "evidence.retrieved is 'yesterday'");
  }

  @Test
  void aDigestThatIsNotADigestIsRefused() {
    refusedUnsigned(e -> change(e.evidence, 1, r -> with(r, "sha256", Optional.of("abc"))), "evidence.sha256");
    refusedSigned(e -> e.signature = Optional.of(with(e.signature.orElseThrow(), "contentSha256", "F".repeat(64))), "signature.content_sha256");
  }

  @Test
  void aFlagThatIsNeitherZeroNorOneIsRefused() {
    refusedUnsigned(e -> change(e.evidence, 0, r -> with(r, "heldInRepository", 2)), "evidence.held_in_repository is 2");
  }

  @Test
  void anIdThatIsNotAnIdIsRefused() {
    refusedUnsigned(e -> e.paper = with(e.paper, "id", "a b"), "a paper id is letters, digits");
    refusedUnsigned(e -> change(e.legal, 0, r -> with(r, "id", "a b")), "a contention id is letters, digits");
  }

  @Test
  void aPaperOfADiscoveryCategoryIsOutsideTheScopeOfTheRegime() {
    refusedUnsigned(e -> e.paper = with(e.paper, "category", "DISCOVERY_REQUEST"), "outside the scope of Fed. R. Civ. P. 11");
  }

  @Test
  void aSignerWithoutContactDetailsIsRefused() {
    refusedSigned(e -> change(e.signers, 0, r -> with(r, "email", " ")), "e-mail address must not be blank");
  }

  @Test
  void aMistakeInTheProgramIsNotReportedAsACorruptStore() {
    // the regime is the one the rows name, and it fails when the model asks it what it excludes: that is a bug in the regime, and the rows are as they were
    RegimeCatalogue broken = RegimeCatalogue.of(Map.of("FRCP 11", new TestRegimes.ExcludesFails()));
    UnsupportedOperationException e = assertThrows(UnsupportedOperationException.class, () -> new RowsToPaper(broken).paper(unsigned().rows()));
    assertEquals("a mistake in the regime", e.getMessage());
    // the model's own refusal of the same rows, by a constructor, is a corrupt store
    refusedUnsigned(row -> row.paper = with(row.paper, "title", " "), "paper.title");
  }

  @Test
  void theMessageNamesThePaperAndTheRowItFailedAt() {
    RowsEdit edit = unsigned();
    change(edit.legal, 1, r -> with(r, "text", " "));
    CorruptStoreException e = assertThrows(CorruptStoreException.class, () -> toPaper.paper(edit.rows()));
    assertTrue(e.getMessage().startsWith("paper RA: legal contention RA-L2: legal_contention.text"), e.getMessage());
  }
}
