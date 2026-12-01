package io.github.metavacua.rule11.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.document.paper.Category;
import io.github.metavacua.rule11.document.paper.CategorySentence;
import io.github.metavacua.rule11.document.paper.CourtSentence;
import io.github.metavacua.rule11.document.paper.DateSentence;
import io.github.metavacua.rule11.document.paper.MatterSentence;
import io.github.metavacua.rule11.document.paper.ProponentSentence;
import io.github.metavacua.rule11.document.representations.AnchorsSentence;
import io.github.metavacua.rule11.document.representations.ArgumentSentence;
import io.github.metavacua.rule11.document.representations.BeliefSentence;
import io.github.metavacua.rule11.document.representations.DerivationSentence;
import io.github.metavacua.rule11.document.representations.ExistingLawSentence;
import io.github.metavacua.rule11.document.representations.IdentifiedAtSentence;
import io.github.metavacua.rule11.document.representations.InquiryAccountSentence;
import io.github.metavacua.rule11.document.representations.LeadInSentence;
import io.github.metavacua.rule11.document.representations.LikelySentence;
import io.github.metavacua.rule11.document.representations.PlanSentence;
import io.github.metavacua.rule11.document.representations.SpecificSentence;
import io.github.metavacua.rule11.document.representations.SupportSentence;
import io.github.metavacua.rule11.document.representations.WarrantedOnEvidenceSentence;
import io.github.metavacua.rule11.document.signature.Capacity;
import io.github.metavacua.rule11.document.signature.ContactSentence;
import io.github.metavacua.rule11.document.signature.EmptyContactSentence;
import io.github.metavacua.rule11.document.signature.SignedSentence;
import io.github.metavacua.rule11.document.signature.SignerSentence;
import io.github.metavacua.rule11.document.signature.UnsignedSentence;
import io.github.metavacua.rule11.document.signature.VerificationSentence;
import io.github.metavacua.rule11.rule.ProvisionId;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Every kind of sentence of a document says exactly what the rule's words and the record's values make of it: a label in the rule's words, a colon, then the
 * value; a full stop unless the author's text already ends the sentence. The author's text is never changed, and no sentence has words of its own.
 */
class SentencesTest {

  private static final Origin ORIGIN = new Origin("X1", "text");

  private static Content content(String text) { return new Content(Statement.of(text), ORIGIN); }

  private static Datum datum(String text) { return Datum.of(text, ORIGIN); }

  private static List<Datum> data(String... texts) { return Arrays.stream(texts).map(SentencesTest::datum).toList(); }

  // ------------------------------------------------------------------------------------------------ the identity

  @TestFactory
  Stream<DynamicTest> theCategorySentenceIsTheRulesLabelThePaperThenTheCategoryInTheRulesWordsAndAFullStop() {
    return Arrays.stream(Category.values()).map(c -> dynamicTest(c.name(), () -> {
      String expected = switch (c) {
        case PLEADING -> "The paper: pleading.";
        case WRITTEN_MOTION -> "The paper: written motion.";
        case OTHER_PAPER -> "The paper: other paper.";
      };
      assertEquals(expected, new CategorySentence(c).text());
      assertEquals(2, new CategorySentence(c).clauses().size());
      assertEquals("The paper:", new CategorySentence(c).clauses().getFirst().text(), "the label is the rule's own words, from its sentence that begins 'The paper must state'");
    }));
  }

  @Test
  void theCourtSentenceIsALabelAndTheCourtAndHasOneFullStopAtMost() {
    assertEquals("The court: The Placeholder Court.", new CourtSentence(datum("The Placeholder Court")).text());
    assertEquals("The court: The Placeholder Court.", new CourtSentence(datum("The Placeholder Court.")).text());
    assertEquals(2, new CourtSentence(datum("c")).clauses().size());
    assertEquals("The court:", new CourtSentence(datum("c")).clauses().getFirst().text());
  }

  @Test
  void theDateSentenceHoldsTheDateAsADateAndShowsItAsTheDayTheMonthInWordsAndTheYearAndAFullStop() {
    DateSentence s = new DateSentence(LocalDate.of(2026, 11, 23), ORIGIN);
    assertEquals("23 November 2026.", s.text());
    assertEquals(LocalDate.of(2026, 11, 23), s.value());
    assertEquals(Datum.of("23 November 2026", ORIGIN), s.date(), "the text is made from the date, so the two cannot disagree");
    assertEquals("1 January 2000.", new DateSentence(LocalDate.of(2000, 1, 1), ORIGIN).text());
    assertEquals("29 February 2000.", new DateSentence(LocalDate.of(2000, 2, 29), ORIGIN).text());
    assertThrows(NullPointerException.class, () -> new DateSentence(null, ORIGIN));
    assertThrows(NullPointerException.class, () -> new DateSentence(LocalDate.of(2000, 1, 1), null));
  }

  @Test
  void theProponentAndTheMatterAreTheAuthorsTextWithAFullStopUnlessItHasOne() {
    assertEquals("A. Proponent, attorney of record.", new ProponentSentence(content("A. Proponent, attorney of record")).text());
    assertEquals("A. Proponent, attorney of record.", new ProponentSentence(content("A. Proponent, attorney of record.")).text());
    assertEquals("Example v. Example.", new MatterSentence(content("Example v. Example")).text());
    assertEquals("Example v. Example?", new MatterSentence(content("Example v. Example?")).text());
  }

  @Test
  void aStatementSentenceIsExactlyWhatTheAuthorWroteWithNothingAdded() {
    assertEquals("The claim is that x", new StatementSentence(content("The claim is that x")).text());
    assertEquals("  Padded  ", new StatementSentence(content("  Padded  ")).text());
    assertEquals(1, new StatementSentence(content("x")).clauses().size());
  }

  // ------------------------------------------------------------------------------------------------ the lead-in of (b)

  @Test
  void theLeadInIsTheRulesOwnWordsOfTheLeadInOfBInTheRulesOrderAndNothingElse() {
    LeadInSentence s = new LeadInSentence();
    assertEquals("By presenting to the court a pleading, written motion, or other paper—whether by signing, filing, submitting, or later advocating it—an attorney or "
        + "unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:", s.text());
    List<RuleWords> words = s.clauses().stream().flatMap(c -> c.spans().stream()).filter(RuleSpan.class::isInstance).map(x -> ((RuleSpan) x).words()).toList();
    assertEquals(List.of(RuleWords.PRESENTING_A_PAPER, RuleWords.ACTS_OF_PRESENTING, RuleWords.THE_SIGNER_CERTIFIES, RuleWords.THE_STANDARD_OF_KNOWLEDGE,
        RuleWords.AN_INQUIRY_REASONABLE_UNDER_THE_CIRCUMSTANCES), words);
    assertEquals(List.of(ProvisionId.B_LEAD_PRESENTING, ProvisionId.B_LEAD_ACTS, ProvisionId.B_LEAD_CERTIFIER, ProvisionId.B_LEAD_STANDARD, ProvisionId.B_LEAD_INQUIRY),
        words.stream().map(RuleWords::provision).toList(), "the five phrases that the outline gives the lead-in, in the rule's order");
    assertTrue(s.clauses().stream().flatMap(c -> c.spans().stream()).allMatch(x -> x instanceof RuleSpan || x instanceof Punctuation), "the rule's words and punctuation, and no other span");
    assertEquals(new LeadInSentence(), s);
  }

  @Test
  void theSignersAccountOfTheInquiryIsTheSignersTextWithAFullStopUnlessItHasOne() {
    assertEquals("The signer read the record.", new InquiryAccountSentence(content("The signer read the record")).text());
    assertEquals("The signer read the record.", new InquiryAccountSentence(content("The signer read the record.")).text());
    assertEquals(1, new InquiryAccountSentence(content("x")).clauses().size());
  }

  // ------------------------------------------------------------------------------------------------ (b)(2)

  @Test
  void existingLawIsALabelThenTheWordsExistingLawThenTheAuthoritiesInParentheses() {
    assertEquals("Warranted by: existing law (A statute).", new ExistingLawSentence(data("A statute")).text());
    assertEquals("Warranted by: existing law (A statute; A case; An order).", new ExistingLawSentence(data("A statute", "A case", "An order")).text());
    assertEquals(2, new ExistingLawSentence(data("A statute")).clauses().size());
  }

  @Test
  void anArgumentIsALabelThenTheSignersOwnStatementOfIt() {
    assertEquals("Warranted by: an argument for extending x.", new ArgumentSentence(content("an argument for extending x")).text());
    assertEquals("Warranted by: an argument for extending x.", new ArgumentSentence(content("an argument for extending x.")).text());
  }

  @Test
  void theAnchorsAreALabelThenTheAuthoritiesSeparatedBySemicolonsAndAFullStop() {
    assertEquals("Existing law: A case.", new AnchorsSentence(data("A case")).text());
    assertEquals("Existing law: A case; A statute.", new AnchorsSentence(data("A case", "A statute")).text());
  }

  // ------------------------------------------------------------------------------------------------ (b)(3)

  @Test
  void evidentiarySupportIsALabelThenTheItemsSeparatedBySemicolonsAndAFullStop() {
    assertEquals("Evidentiary support: an item.", new SupportSentence(data("an item")).text());
    assertEquals("Evidentiary support: an item; another item.", new SupportSentence(data("an item", "another item")).text());
  }

  @Test
  void theMeansOfDerivationIsTheAuthorsTextAsWrittenOneSpanWithNoLabelAndNoFullStop() {
    DerivationSentence one = new DerivationSentence(content("Query: SELECT 1;"));
    assertEquals("Query: SELECT 1;", one.text());
    assertEquals(1, one.clauses().size());
    assertEquals(1, one.clauses().get(0).spans().size());
    assertEquals("Queries:\nSELECT 1;\nSELECT 2", new DerivationSentence(content("Queries:\nSELECT 1;\nSELECT 2")).text(), "new lines and a missing full stop are the author's");
    assertThrows(NullPointerException.class, () -> new DerivationSentence(null));
  }

  @Test
  void theIdentificationSentencesAreEachALabelInTheRulesWordsThenTheSignersStatement() {
    assertEquals("Specifically so identified: the report.", new SpecificSentence(content("the report")).text());
    assertEquals("Will likely have evidentiary support: an expert was retained.", new LikelySentence(content("an expert was retained")).text());
    assertEquals("Further investigation or discovery: a report is requested.", new PlanSentence(content("a report is requested.")).text());
    assertEquals("Position 6.", new IdentifiedAtSentence(datum("Position 6")).text(), "the place where the identification is made has no label: it is not what is identified");
  }

  // ------------------------------------------------------------------------------------------------ (b)(4)

  @Test
  void aDenialOnTheEvidenceIsALabelThenTheItems() {
    assertEquals("Warranted on the evidence: an item; another item.", new WarrantedOnEvidenceSentence(data("an item", "another item")).text());
  }

  @Test
  void aDenialOnBeliefIsTheRulesTwoPhrasesThenTheSignersIdentification() {
    assertEquals("Reasonably based on belief or a lack of information, specifically so identified: a lack of information.", new BeliefSentence(content("a lack of information")).text());
    assertEquals(2, new BeliefSentence(content("x")).clauses().size());
  }

  // ------------------------------------------------------------------------------------------------ (a)

  @Test
  void theUnsignedSentenceAndTheEmptySlotAreTheRulesWordsAndADash() {
    assertEquals("Unsigned.", new UnsignedSentence().text());
    assertEquals("Address, e-mail address, and telephone number: —", new EmptyContactSentence().text());
  }

  @Test
  void theContactSentenceIsALabelThenTheAddressTheEmailAndTheTelephoneNumberInThatOrder() {
    assertEquals("Address, e-mail address, and telephone number: 1 Way; a@example.invalid; +0 000.", new ContactSentence(datum("1 Way"), datum("a@example.invalid"), datum("+0 000")).text());
  }

  @TestFactory
  Stream<DynamicTest> aSignerSentenceIsTheNameAndTheCapacityInTheRulesWords() {
    return Arrays.stream(Capacity.values()).map(c -> dynamicTest(c.name(), () -> {
      String expected = switch (c) {
        case ATTORNEY_OF_RECORD -> "A. Signer, attorney of record.";
        case UNREPRESENTED_PARTY -> "A. Signer, unrepresented party.";
      };
      assertEquals(expected, new SignerSentence(datum("A. Signer"), c).text());
    }));
  }

  @Test
  void theSignedSentenceSaysWhenAndOverWhatDigest() {
    assertEquals("Signed: 3 January 2000 (sha256:abc).", new SignedSentence(LocalDate.of(2000, 1, 3), new Origin("P", "signature/date"), datum("sha256:abc")).text());
  }

  @Test
  void theAffidavitSentenceIsALabelThenWhoDeclaresThenWhatIsDeclaredAsWritten() {
    assertEquals("Affidavit: A. Declarant: The declarant states x.", new VerificationSentence(datum("A. Declarant"), content("The declarant states x.")).text());
  }

  // ------------------------------------------------------------------------------------------------ all of them

  @Test
  void aSentencesTextIsTheTextOfItsClausesInOrder() {
    Sentence s = new SpecificSentence(content("the report"));
    StringBuilder expected = new StringBuilder();
    for (Clause c : s.clauses()) expected.append(c.text());
    assertEquals(expected.toString(), s.text());
    assertTrue(s.clauses().size() >= 1);
  }
}
