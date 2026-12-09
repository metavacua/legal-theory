package io.github.metavacua.rule11.compose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.representations.AnchorsSentence;
import io.github.metavacua.rule11.document.representations.ArgumentWarrant;
import io.github.metavacua.rule11.document.representations.BeliefDenialParagraph;
import io.github.metavacua.rule11.document.representations.DenialsBody;
import io.github.metavacua.rule11.document.representations.ExistingLawSentence;
import io.github.metavacua.rule11.document.representations.ExistingLawWarrant;
import io.github.metavacua.rule11.document.representations.IdentifiedParagraph;
import io.github.metavacua.rule11.document.representations.LegalContentionParagraph;
import io.github.metavacua.rule11.document.representations.Mode;
import io.github.metavacua.rule11.document.representations.SupportedParagraph;
import io.github.metavacua.rule11.document.representations.WarrantedDenialParagraph;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;
import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.legal.ArgumentMode;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * {@code Rule11Composer} for every alternative of every sealed type of the model: a paper that is unsigned or signed; a signer who is an attorney of
 * record or an unrepresented party; a paper that is verified or need not be; a warrant that is existing law or an argument, in each of the four modes;
 * support that is evidence or an identification, with each detail of an identification stated or not; a denial on the evidence or on belief; a paper with
 * no denials, that says it has none, or that has some; and each category of paper. What each makes in the document is checked sentence by sentence.
 */
class ComposerAlternativesTest {

  private final Rule11Composer composer = new Rule11Composer();

  private static List<String> texts(List<? extends Sentence> sentences) { return sentences.stream().map(Sentence::text).toList(); }

  private static List<String> texts(Node node) { return texts(node.sentences()); }

  // ------------------------------------------------------------------------------------------------ the identity

  @Test
  void theIdentityHasTheTitleAsItsHeadingAndTheSentencesOfWhatThePaperIsTheCourtItIsPresentedToWhoPresentsItWhenAndInWhatMatter() {
    Document<UnsignedPart> d = composer.compose(Fixtures.everyKind());
    assertEquals("identity", d.identity().id());
    assertEquals("A fixture answer in a matter that does not exist", d.identity().heading().orElseThrow().text());
    assertEquals(List.of("The paper: pleading.", "The court: The fixture court (a placeholder).", "A. Fixture, attorney of record (a placeholder).", "1 January 2000.", "Example v. Example (a placeholder)."),
        texts(d.identity().paragraph()));
    assertEquals(List.of("The paper: other paper.", "An unrepresented fixture (a placeholder).", "1 January 2000.", "Example v. Example (a placeholder)."), texts(composer.compose(Fixtures.smallest()).identity().paragraph()),
        "a paper that names no court has no sentence about one: nothing is said in its place");
    assertEquals(Optional.empty(), composer.compose(Fixtures.smallest()).identity().paragraph().court());
  }

  @TestFactory
  Stream<DynamicTest> theCategorySentenceNamesEachCategoryThatRule11aGoverns() {
    return Stream.of(PaperCategory.PLEADING, PaperCategory.WRITTEN_MOTION, PaperCategory.OTHER_PAPER).map(c -> dynamicTest(c.name(), () -> {
      String expected = switch (c) {
        case PLEADING -> "The paper: pleading.";
        case WRITTEN_MOTION -> "The paper: written motion.";
        case OTHER_PAPER -> "The paper: other paper.";
        case DISCLOSURE, DISCOVERY_REQUEST, DISCOVERY_RESPONSE, DISCOVERY_OBJECTION, DISCOVERY_MOTION -> throw new AssertionError(c + " is outside Rule 11");
      };
      assertEquals(expected, composer.compose(Samples.paperOf(new Frcp11(), c, Samples.emptyBody())).identity().paragraph().category().text());
    }));
  }

  @Test
  void theDateIsInEnglishWithTheDayUnpaddedAndTheDocumentKeepsTheDateAsADateToo() {
    var paper = Samples.pleading(Samples.emptyBody());
    assertEquals("1 January 2000.", composer.compose(paper).identity().paragraph().date().text());
    assertEquals(java.time.LocalDate.of(2000, 1, 1), composer.compose(paper).identity().paragraph().date().value());
  }

  // ------------------------------------------------------------------------------------------------ (a): unsigned, signed, signers, verification

  @Test
  void anUnsignedPaperHasTheUnsignedParagraphAndTheEmptySlotForTheSignersContactDetails() {
    Document<UnsignedPart> d = composer.compose(Fixtures.smallest());
    assertEquals(List.of("Unsigned.", "Address, e-mail address, and telephone number: —"), texts(d.signature().unsigned()));
    assertEquals("a_unsigned", d.signature().unsigned().id());
    assertEquals(List.of(d.signature().unsigned()), d.signature().children());
    assertEquals(Optional.empty(), d.signature().verification(), "a paper that need not be verified has no affidavit paragraph");
  }

  @Test
  void aSignedPaperHasAParagraphForEachSignerInTheOrderOfTheSignatureThenTheSignedParagraph() {
    Document<SignedPart> d = composer.compose(Fixtures.signed(Fixtures.smallest()));
    List<String> ids = d.signature().children().stream().map(Node::id).toList();
    assertEquals(List.of("a_signer_1", "a_signer_2", "a_signed"), ids);
    assertEquals(List.of("A. Fixture (a placeholder), attorney of record.",
        "Address, e-mail address, and telephone number: 1 Fixture Way, Fixtureville (not an address); attorney@example.invalid; +0 000 000 0001."),
        texts(d.signature().signers().getFirst()));
    assertEquals(List.of("B. Fixture (a placeholder), unrepresented party.",
        "Address, e-mail address, and telephone number: 2 Fixture Way, Fixtureville (not an address); party@example.invalid; +0 000 000 0002."),
        texts(d.signature().signers().get(1)));
  }

  @Test
  void theSignedParagraphSaysWhenAndOverWhatDigestItWasSigned() {
    var signed = Fixtures.signed(Fixtures.everyKind());
    Document<SignedPart> d = composer.compose(signed);
    assertEquals(List.of("Signed: 3 January 2000 (sha256:" + signed.signature().contentDigest().hex() + ")."), texts(d.signature().signed()));
    assertEquals("a_signed", d.signature().signed().id());
  }

  @Test
  void theSignersOfASignatureAreTheOnesAtRecordAndNoMoreAndNoFewer() {
    var signed = Fixtures.signed(Fixtures.smallest());
    assertEquals(signed.signature().signers().size(), composer.compose(signed).signature().signers().size());
    assertEquals(2, composer.compose(signed).signature().signers().size());
  }

  @Test
  void aVerifiedPaperHasTheAffidavitParagraphInEitherStateAndAPaperThatNeedNotBeHasNone() {
    String affidavit = "Affidavit: A. Declarant (a placeholder): The declarant states that this is a test fixture.";
    UnsignedPaper<Frcp11> verified = Fixtures.everyKind();
    assertEquals(List.of(affidavit), texts(composer.compose(verified).signature().verification().orElseThrow()));
    assertEquals(List.of(affidavit), texts(composer.compose(Fixtures.signed(verified)).signature().verification().orElseThrow()));
    assertEquals("a_verification", composer.compose(verified).signature().verification().orElseThrow().id());
    assertEquals(Optional.empty(), composer.compose(Fixtures.smallest()).signature().verification());
    assertEquals(Optional.empty(), composer.compose(Fixtures.signed(Fixtures.smallest())).signature().verification());
    // The affidavit paragraph follows the paragraphs of the state of the paper, as the last child of subdivision (a).
    assertEquals("a_verification", composer.compose(verified).signature().children().get(1).id());
    assertEquals("a_verification", composer.compose(Fixtures.signed(verified)).signature().children().get(3).id());
  }

  @Test
  void theStateOfThePaperIsTheTypeOfTheDocumentWhicheverWayItIsComposed() {
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    assertInstanceOf(UnsignedPart.class, composer.compose(u).signature());
    assertInstanceOf(SignedPart.class, composer.compose(Fixtures.signed(u)).signature());
    io.github.metavacua.rule11.domain.paper.Paper<Frcp11> asPaper = u;
    assertInstanceOf(UnsignedPart.class, composer.compose(asPaper).signature());
    asPaper = Fixtures.signed(u);
    assertInstanceOf(SignedPart.class, composer.compose(asPaper).signature());
  }

  // ------------------------------------------------------------------------------------------------ the lead-in of (b)

  private static final String LEAD_IN = "By presenting to the court a pleading, written motion, or other paper—whether by signing, filing, submitting, or later advocating it—an attorney "
      + "or unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:";

  @Test
  void theLeadInIsTheFirstThingInBInTheRulesWordsAndHasNeitherANumberNorAHeading() {
    for (UnsignedPaper<Frcp11> paper : List.of(Fixtures.smallest(), Fixtures.everyKind())) {
      var lead = composer.compose(paper).representations().leadIn();
      assertEquals("b_lead", lead.id());
      assertEquals(Optional.empty(), lead.heading());
      assertEquals("b_lead_1", lead.leadIn().id());
      assertEquals(Optional.empty(), lead.leadIn().heading());
      assertEquals(List.of(LEAD_IN), texts(lead.leadIn()));
      assertEquals("b_lead", composer.compose(paper).representations().children().getFirst().id());
    }
  }

  @Test
  void theSignersOwnAccountOfTheInquiryIsASecondParagraphOfTheLeadInOnlyIfThePaperHasOne() {
    assertEquals(Optional.empty(), composer.compose(Fixtures.smallest()).representations().leadIn().inquiry());
    var lead = composer.compose(Fixtures.everyKind()).representations().leadIn();
    assertEquals(List.of("b_lead_1", "b_lead_2"), lead.children().stream().map(Node::id).toList());
    assertEquals(List.of("The signer made the fixture inquiry of the fixture records and of the fixture witness (a placeholder)."), texts(lead.inquiry().orElseThrow()));
    var content = lead.inquiry().orElseThrow().account().account();
    assertEquals(new io.github.metavacua.rule11.document.Origin("FX1", "inquiry"), content.origin());
    assertEquals(Fixtures.everyKind().body().inquiry().orElseThrow(), content.statement(), "the account is the signer's own text, as written");
  }

  @Test
  void aSelectionOfAPaperCarriesTheLeadInAndTheAccountOfTheInquiryBecauseItIsAPaperOfItsOwn() {
    UnsignedPaper<Frcp11> paper = Fixtures.everyKind();
    UnsignedPaper<Frcp11> selection = paper.restrictedTo(new io.github.metavacua.rule11.domain.paper.PaperId("FX1-SEL"), io.github.metavacua.rule11.shared.Statement.of("A selection of the fixture"),
        Fixtures.factIds(paper));
    var lead = composer.compose(selection).representations().leadIn();
    assertEquals(List.of(LEAD_IN), texts(lead.leadIn()));
    assertEquals(composer.compose(paper).representations().leadIn().inquiry().orElseThrow().account().account().statement(), lead.inquiry().orElseThrow().account().account().statement());
    assertEquals("FX1-SEL", lead.inquiry().orElseThrow().account().account().origin().owner(), "the account is the selection's: it is a paper of its own");
  }

  // ------------------------------------------------------------------------------------------------ (b)(2): warrants

  private List<LegalContentionParagraph> legalParagraphsOf(UnsignedPaper<Frcp11> paper) {
    return composer.compose(paper).representations().legal().paragraphs();
  }

  @Test
  void aLegalContentionIsItsOwnTextThenOneOrMoreSentencesForEachWarrantAndTheNumberAndTheHeadingMakeItsHeading() {
    List<LegalContentionParagraph> paragraphs = legalParagraphsOf(TestPapers.warrantsInEveryMode());
    assertEquals(List.of("L1", "L2", "L3", "L4"), paragraphs.stream().map(LegalContentionParagraph::id).toList());
    assertEquals("1. A heading (a placeholder)", paragraphs.get(0).heading().orElseThrow().text());
    assertEquals("2.", paragraphs.get(1).heading().orElseThrow().text());
    assertEquals(List.of(
        "Extend (a placeholder).",
        "Warranted by: an argument for extending the statute.",
        "Existing law: A statute (a placeholder); A case (a placeholder)."), texts(paragraphs.get(0)));
  }

  @Test
  void anArgumentThatEndsAFullStopIsNotGivenASecondAndOneThatDoesNotIsGivenOneAndAnchorsAreOnlyThereIfThereAreAny() {
    List<LegalContentionParagraph> paragraphs = legalParagraphsOf(TestPapers.warrantsInEveryMode());
    assertEquals(List.of("Modify (a placeholder).", "Warranted by: an argument for modifying the statute."), texts(paragraphs.get(1)));
    assertEquals(List.of("Reverse (a placeholder).", "Warranted by: an argument for reversing the case.", "Existing law: A case (a placeholder)."), texts(paragraphs.get(2)));
  }

  @Test
  void existingLawNamesItsAuthoritiesInParenthesesSeparatedBySemicolonsAndAWarrantOfEachKindComesInTheOrderGiven() {
    LegalContentionParagraph l4 = legalParagraphsOf(TestPapers.warrantsInEveryMode()).get(3);
    assertEquals(List.of("Establish (a placeholder).",
        "Warranted by: existing law (A statute (a placeholder); A case (a placeholder)).",
        "Warranted by: an argument for establishing new law."), texts(l4));
    assertInstanceOf(ExistingLawWarrant.class, l4.warrants().getFirst());
    assertInstanceOf(ArgumentWarrant.class, l4.warrants().get(1));
  }

  @TestFactory
  Stream<DynamicTest> eachModeOfArgumentBecomesTheRulesWordsForThatMode() {
    var paper = TestPapers.warrantsInEveryMode();
    List<LegalContentionParagraph> paragraphs = legalParagraphsOf(paper);
    record Case(ArgumentMode mode, Mode expected, int contention, int warrant) { }
    return Stream.of(
        new Case(ArgumentMode.EXTEND, Mode.EXTENDING, 0, 0), new Case(ArgumentMode.MODIFY, Mode.MODIFYING, 1, 0),
        new Case(ArgumentMode.REVERSE, Mode.REVERSING, 2, 0), new Case(ArgumentMode.ESTABLISH_NEW_LAW, Mode.ESTABLISHING_NEW_LAW, 3, 1))
        .map(c -> dynamicTest(c.mode().name(), () -> {
          ArgumentWarrant warrant = (ArgumentWarrant) paragraphs.get(c.contention()).warrants().get(c.warrant());
          assertEquals(c.expected(), warrant.mode());
        }));
  }

  @Test
  void aContentionEstablishesNewLawIfAndOnlyIfOneOfItsWarrantsIsAnArgumentForEstablishingNewLaw() {
    List<LegalContentionParagraph> paragraphs = legalParagraphsOf(TestPapers.warrantsInEveryMode());
    assertEquals(List.of(false, false, false, true), paragraphs.stream().map(LegalContentionParagraph::establishesNewLaw).toList());
  }

  @Test
  void anAuthorityThatHasALinkIsADatumThatLinksAndOneThatHasNoneDoesNot() {
    List<LegalContentionParagraph> paragraphs = legalParagraphsOf(TestPapers.warrantsInEveryMode());
    ExistingLawSentence existing = ((ExistingLawWarrant) paragraphs.get(3).warrants().getFirst()).existing();
    assertEquals(Optional.empty(), existing.authorities().getFirst().link());
    assertEquals(Optional.of(URI.create("https://example.invalid/case")), existing.authorities().get(1).link());
    AnchorsSentence anchors = ((ArgumentWarrant) paragraphs.get(2).warrants().getFirst()).anchors().orElseThrow();
    assertEquals(Optional.of(URI.create("https://example.invalid/case")), anchors.authorities().getFirst().link());
  }

  @Test
  void legalContentionsComeInTheOrderOfTheirNumbersNotTheOrderTheyWereListed() {
    var paper = TestPapers.contentionsListedOutOfOrder();
    assertEquals(List.of("L2", "L1"), paper.body().legal().stream().map(c -> c.id().value()).toList());
    assertEquals(List.of("L1", "L2"), legalParagraphsOf(paper).stream().map(LegalContentionParagraph::id).toList());
  }

  @Test
  void aPaperWithNoLegalContentionsHasTheSectionAndNoParagraphs() {
    assertEquals(List.of(), composer.compose(Fixtures.smallest()).representations().legal().paragraphs());
    assertEquals("(b)(2) Claims, defenses, and other legal contentions", composer.compose(Fixtures.smallest()).representations().legal().heading().orElseThrow().text());
  }

  // ------------------------------------------------------------------------------------------------ (b)(3): support and identification

  @Test
  void evidencedFactsAreInTheFirstSubsectionOnlyAndAnticipatedFactsInTheSecondOnly() {
    var onlySupported = composer.compose(TestPapers.onlySupportedFacts()).representations().factual();
    assertTrue(onlySupported.supported().isPresent());
    assertEquals(Optional.empty(), onlySupported.identified());
    var onlyIdentified = composer.compose(TestPapers.onlyAnticipatedFacts()).representations().factual();
    assertEquals(Optional.empty(), onlyIdentified.supported());
    assertTrue(onlyIdentified.identified().isPresent());
    var neither = composer.compose(Fixtures.smallest()).representations().factual();
    assertEquals(Optional.empty(), neither.supported());
    assertEquals(Optional.empty(), neither.identified());
    assertEquals(List.of(), neither.children());
  }

  @Test
  void aPaperWithBothKindsOfFactHasTheSupportedSubsectionFirst() {
    var both = composer.compose(Fixtures.everyKind()).representations().factual();
    assertEquals(List.of("b_3_supported", "b_3_identified"), both.children().stream().map(Node::id).toList());
    assertEquals(List.of("FX-F1"), both.supported().orElseThrow().paragraphs().stream().map(SupportedParagraph::id).toList());
    assertEquals(List.of("FX-F2", "FX-F3"), both.identified().orElseThrow().paragraphs().stream().map(IdentifiedParagraph::id).toList());
  }

  @Test
  void factualContentionsComeInTheOrderOfTheirNumbersInEachSubsection() {
    var factual = composer.compose(TestPapers.contentionsListedOutOfOrder()).representations().factual();
    assertEquals(List.of("F2", "F3"), factual.supported().orElseThrow().paragraphs().stream().map(SupportedParagraph::id).toList());
    assertEquals(List.of(2, 3), factual.supported().orElseThrow().paragraphs().stream().map(SupportedParagraph::number).toList());
    assertEquals(List.of("F1"), factual.identified().orElseThrow().paragraphs().stream().map(IdentifiedParagraph::id).toList());
  }

  @Test
  void anItemOfEvidenceIsItsDescriptionThenItsAddressIfTheRepositoryDoesNotHoldItTheDayItWasReadAndItsWholeDigestAndLinksToItsSource() {
    SupportedParagraph p = composer.compose(TestPapers.evidenceInEveryForm()).representations().factual().supported().orElseThrow().paragraphs().getFirst();
    String digest = "abcdef01".repeat(8);
    assertEquals(List.of("The fact is a placeholder.",
        "Evidentiary support: a plain item (a placeholder) (https://example.invalid/EV1); "
            + "an item with a date (a placeholder) (https://example.invalid/EV2, read on 2000-01-02); "
            + "an item with a digest (a placeholder) (https://example.invalid/EV3, SHA-256 " + digest + "); "
            + "an item with both (a placeholder) (https://example.invalid/EV4, read on 2000-01-02, SHA-256 " + digest + "); "
            + "an item that the repository holds (a placeholder)."),
        texts(p));
    List<Datum> items = p.support().evidence();
    assertEquals(5, items.size());
    for (int i = 0; i < 4; i++) assertEquals(Optional.of(URI.create("https://example.invalid/EV" + (i + 1))), items.get(i).link(), "item " + (i + 1));
    assertEquals(Optional.of(URI.create("evidence/EV5.md")), items.get(4).link(), "a link to the file that the repository holds, which the paper does not show as words");
    assertTrue(texts(p).get(1).contains(digest), "the digest is shown whole");
  }

  @Test
  void anAddressThatNamesNothingAReaderCanFetchIsNotShownAndItsDigestIsAndTheContentAddressStaysTheLinkOfTheItem() {
    SupportedParagraph p = composer.compose(TestPapers.evidenceAtAContentAddress()).representations().factual().supported().orElseThrow().paragraphs().getFirst();
    String digest = "abcdef01".repeat(8);
    assertEquals(List.of("The fact is a placeholder.", "Evidentiary support: an archive (a placeholder) (SHA-256 " + digest + "); a page (a placeholder) (https://example.invalid/EV2)."), texts(p),
        "the content address is the digest, which the same parentheses print in full; the address of a web page is printed");
    assertEquals(List.of(Optional.of(URI.create("ni:///sha-256;EV1")), Optional.of(URI.create("https://example.invalid/EV2"))), p.support().evidence().stream().map(Datum::link).toList());
  }

  @Test
  void aSpecificIdentificationIsTheContentionsOwnSentenceAndWhatTheSignerStatesBeyondItIsShownOnceInTheRulesOrder() {
    var nothing = composer.compose(TestPapers.identificationsThatStateNothingOrOnlyWhatIsIdentified()).representations().factual().identified().orElseThrow().paragraphs();
    var more = composer.compose(TestPapers.identificationsThatStateWhyAndHowOrEverything()).representations().factual().identified().orElseThrow().paragraphs();
    IdentifiedParagraph p = nothing.getFirst();
    assertEquals(List.of("The record is expected to say that the memo exists."), texts(p), "the contention's own sentence identifies it, and nothing more is stated: nothing is said twice");
    assertEquals(List.of("The log is expected to exist.", "Specifically so identified: the log."), texts(nothing.get(1)));
    assertEquals(List.of("The minutes are expected to say that the vote was taken.", "Will likely have evidentiary support: the minutes were kept.",
        "Further investigation or discovery: a subpoena is served."), texts(more.get(0)));
    assertEquals(List.of("The report is expected to be written.", "Specifically so identified: the report.", "Will likely have evidentiary support: an expert is retained.",
        "Further investigation or discovery: a report is requested.", "Position 6."), texts(more.get(1)));
    assertTrue(p.specific().isEmpty() && p.likely().isEmpty() && p.plan().isEmpty() && p.source().isEmpty());
    assertTrue(nothing.get(1).specific().isPresent() && nothing.get(1).likely().isEmpty() && nothing.get(1).plan().isEmpty());
    assertTrue(more.get(0).specific().isEmpty() && more.get(0).likely().isPresent() && more.get(0).plan().isPresent());
  }

  @Test
  void whatTheItemHasIsShownAndNoTextIsComparedWithAnotherToDecideWhatToShow() {
    var item = Samples.evidence("EV1", "an item read on 2000-01-02 (a placeholder)", Optional.of(java.time.LocalDate.of(2000, 1, 2)), Optional.empty());
    var paper = Samples.pleading(Samples.bodyOfFacts(Samples.fact("F1", 1, "The fact is a placeholder.", Samples.evidenced(item))));
    SupportedParagraph p = composer.compose(paper).representations().factual().supported().orElseThrow().paragraphs().getFirst();
    assertEquals("Evidentiary support: an item read on 2000-01-02 (a placeholder) (https://example.invalid/EV1, read on 2000-01-02).", p.support().text(),
        "the author's description says the day and the record has it: both are shown, and the model does not read the one to leave out the other");
  }

  @Test
  void theMeansOfDerivationOfEachItemThatHasOneFollowsTheSupportInTheOrderOfTheItemsAndNamesTheItemInItsOrigin() {
    var document = composer.compose(TestPapers.derivationsOfEvidence());
    SupportedParagraph fact = document.representations().factual().supported().orElseThrow().paragraphs().getFirst();
    assertEquals(List.of("The fact is a placeholder.", "Evidentiary support: a first item (a placeholder) (https://example.invalid/EV1); a second item (a placeholder) (https://example.invalid/EV2); "
        + "a third item (a placeholder) (https://example.invalid/EV3).", "Query: SELECT 1;", "Queries:\nSELECT 2;\nSELECT 3;"), texts(fact));
    assertEquals(List.of(new io.github.metavacua.rule11.document.Origin("F1", "derivation/EV1"), new io.github.metavacua.rule11.document.Origin("F1", "derivation/EV3")),
        fact.derivations().stream().map(d -> d.derivation().origin()).toList());
    WarrantedDenialParagraph denial = ((DenialsBody.Listed) document.representations().denials().body()).warranted().orElseThrow().paragraphs().getFirst();
    assertEquals(List.of("The denial is a placeholder.", "Warranted on the evidence: a denying item (a placeholder) (https://example.invalid/EV4).", "Query: SELECT 4;"), texts(denial));
    assertEquals(new io.github.metavacua.rule11.document.Origin("D1", "derivation/EV4"), denial.derivations().getFirst().derivation().origin());
  }

  @Test
  void anItemOfEvidenceWithNoMeansOfDerivationHasNoSentenceForIt() {
    for (SupportedParagraph p : composer.compose(TestPapers.evidenceInEveryForm()).representations().factual().supported().orElseThrow().paragraphs()) {
      assertEquals(List.of(), p.derivations());
      assertEquals(2, p.sentences().size());
    }
  }

  @Test
  void anEvidencedContentionIsItsOwnSentenceAndItsSupportAndStatesNoIdentification() {
    for (SupportedParagraph p : composer.compose(TestPapers.onlySupportedFacts()).representations().factual().supported().orElseThrow().paragraphs()) {
      assertEquals(2, p.sentences().size(), "the contention and the support: the rule's two alternatives are exclusive");
    }
  }

  @Test
  void theSourceOfAnIdentificationIsASentenceOfItsOwnThatLinksIfTheSourceHasAFileHasNoLabelAndBeginsWithACapitalAndThereIsNoneIfThereIsNoSource() {
    var paragraphs = composer.compose(TestPapers.sourcesOfIdentifications()).representations().factual().identified().orElseThrow().paragraphs();
    IdentifiedParagraph first = paragraphs.getFirst();
    IdentifiedParagraph second = paragraphs.get(1);
    assertEquals("Position 6.", first.source().orElseThrow().text());
    assertEquals(Optional.of(URI.create("evidence/position-6.md")), first.source().orElseThrow().source().link());
    assertEquals("Position 7.", second.source().orElseThrow().text());
    assertEquals(Optional.empty(), second.source().orElseThrow().source().link());
    assertEquals(new io.github.metavacua.rule11.document.Origin("F1", "source"), first.source().orElseThrow().source().origin());
    var noSource = composer.compose(TestPapers.onlyAnticipatedFacts()).representations().factual().identified().orElseThrow().paragraphs().getFirst();
    assertEquals(Optional.empty(), noSource.source());
    assertEquals(List.of("The expected fact is a placeholder.", "Specifically so identified: the log."), texts(noSource));
  }

  // ------------------------------------------------------------------------------------------------ (b)(4): denials

  @Test
  void aPaperWithNoDenialsHasTheSectionAndNothingUnderIt() {
    var denials = composer.compose(Fixtures.smallest()).representations().denials();
    assertInstanceOf(DenialsBody.Empty.class, denials.body());
    assertEquals(List.of(), denials.children());
    assertEquals("(b)(4) Denials of factual contentions", denials.heading().orElseThrow().text());
  }

  @Test
  void aPaperThatSaysItDeniesNothingHasTheSignersStatementAsItsOnlyParagraph() {
    var denials = composer.compose(TestPapers.denialsNoneStated()).representations().denials();
    DenialsBody.Stated stated = assertInstanceOf(DenialsBody.Stated.class, denials.body());
    assertEquals("b_4_none", stated.paragraph().id());
    assertEquals(List.of("The paper denies no factual contention (a placeholder)."), texts(stated.paragraph()));
    assertEquals(List.of(stated.paragraph()), denials.children());
  }

  @Test
  void denialsOnTheEvidenceAreInTheFirstSubsectionOnlyAndEachIsItsTextThenTheEvidence() {
    var denials = composer.compose(TestPapers.denialsOnTheEvidenceOnly()).representations().denials();
    DenialsBody.Listed listed = assertInstanceOf(DenialsBody.Listed.class, denials.body());
    assertEquals(Optional.empty(), listed.belief());
    List<WarrantedDenialParagraph> paragraphs = listed.warranted().orElseThrow().paragraphs();
    assertEquals(List.of("D1", "D2"), paragraphs.stream().map(WarrantedDenialParagraph::id).toList());
    assertEquals(List.of(1, 2), paragraphs.stream().map(WarrantedDenialParagraph::number).toList());
    assertEquals(List.of("The first denial is a placeholder.", "Warranted on the evidence: a first item (a placeholder) (https://example.invalid/EV1)."), texts(paragraphs.get(0)));
    assertEquals("1.", paragraphs.get(0).heading().orElseThrow().text());
  }

  @Test
  void denialsOnBeliefAreInTheSecondSubsectionOnlyAndEachIsItsTextThenTheIdentificationInTheRulesWords() {
    var denials = composer.compose(TestPapers.denialsOnBeliefOnly()).representations().denials();
    DenialsBody.Listed listed = assertInstanceOf(DenialsBody.Listed.class, denials.body());
    assertEquals(Optional.empty(), listed.warranted());
    BeliefDenialParagraph paragraph = listed.belief().orElseThrow().paragraphs().getFirst();
    assertEquals(List.of("The denial is a placeholder.",
        "Reasonably based on belief or a lack of information, specifically so identified: a lack of information (a placeholder)."), texts(paragraph));
  }

  @Test
  void theNumberOfADenialIsItsPlaceAmongAllTheDenialsAcrossBothSubsections() {
    var denials = composer.compose(TestPapers.denialsOnBothInTheOrderBeliefEvidenceBelief()).representations().denials();
    DenialsBody.Listed listed = assertInstanceOf(DenialsBody.Listed.class, denials.body());
    assertEquals(List.of("b_4_warranted", "b_4_identified"), denials.children().stream().map(Node::id).toList());
    assertEquals(List.of(2), listed.warranted().orElseThrow().paragraphs().stream().map(WarrantedDenialParagraph::number).toList());
    assertEquals(List.of(1, 3), listed.belief().orElseThrow().paragraphs().stream().map(BeliefDenialParagraph::number).toList());
    assertEquals(List.of("D2"), listed.warranted().orElseThrow().paragraphs().stream().map(WarrantedDenialParagraph::id).toList());
    assertEquals(List.of("D1", "D3"), listed.belief().orElseThrow().paragraphs().stream().map(BeliefDenialParagraph::id).toList());
  }

  // ------------------------------------------------------------------------------------------------ (b)(1)

  @Test
  void thePurposeIsTheSignersOwnWordsAndNothingIsAddedToThem() {
    var d = composer.compose(Fixtures.everyKind());
    assertEquals(List.of("This paper is a test fixture. It makes no representation about any real matter."), texts(d.representations().purpose().paragraph()));
    assertEquals("b_1_1", d.representations().purpose().paragraph().id());
    assertEquals("(b)(1) Not being presented for any improper purpose", d.representations().purpose().heading().orElseThrow().text());
  }
}
