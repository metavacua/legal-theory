package io.github.metavacua.rule11.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import io.github.metavacua.rule11.document.representations.ExistingLawSentence;
import io.github.metavacua.rule11.document.representations.IdentifiedAtSentence;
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
import io.github.metavacua.rule11.shared.NonEmpty;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Every kind of sentence of a document says exactly what the rule's words and the record's values make of it: a label in the rule's words, a colon, then the
 * value; a full stop unless the author's text already ends the sentence. The author's text is never changed, and no sentence has words of its own.
 */
class SentencesTest {

  private static final Origin ORIGIN = new Origin("X1", "text");

  private static Content content(String text) { return new Content(Statement.of(text), ORIGIN); }

  private static Datum datum(String text) { return Datum.of(text, ORIGIN); }

  private static NonEmpty<Datum> data(String first, String... more) { return NonEmpty.of(datum(first), Arrays.stream(more).map(SentencesTest::datum).toArray(Datum[]::new)); }

  // ------------------------------------------------------------------------------------------------ the identity

  @TestFactory
  Stream<DynamicTest> theCategorySentenceIsTheRulesWordsCapitalisedWithAFullStop() {
    return Arrays.stream(Category.values()).map(c -> dynamicTest(c.name(), () -> {
      String expected = switch (c) {
        case PLEADING -> "Pleading.";
        case WRITTEN_MOTION -> "Written motion.";
        case OTHER_PAPER -> "Other paper.";
      };
      assertEquals(expected, new CategorySentence(c).text());
      assertEquals(1, new CategorySentence(c).clauses().size());
    }));
  }

  @Test
  void theCourtSentenceIsALabelAndTheCourtAndHasOneFullStopAtMost() {
    assertEquals("The court: The Placeholder Court.", new CourtSentence(datum("The Placeholder Court")).text());
    assertEquals("The court: The Placeholder Court.", new CourtSentence(datum("The Placeholder Court.")).text());
    assertEquals(2, new CourtSentence(datum("c")).clauses().size());
    assertEquals("The court:", new CourtSentence(datum("c")).clauses().head().text());
  }

  @Test
  void theDateSentenceIsTheDateAndAFullStopAndKeepsTheDateAsADate() {
    DateSentence s = new DateSentence(datum("23 November 2026"), LocalDate.of(2026, 11, 23));
    assertEquals("23 November 2026.", s.text());
    assertEquals(LocalDate.of(2026, 11, 23), s.value());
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
  void theIdentificationSentencesAreEachALabelInTheRulesWordsThenTheSignersStatement() {
    assertEquals("Specifically so identified: the report.", new SpecificSentence(content("the report")).text());
    assertEquals("Will likely have evidentiary support: an expert was retained.", new LikelySentence(content("an expert was retained")).text());
    assertEquals("Further investigation or discovery: a report is requested.", new PlanSentence(content("a report is requested.")).text());
    assertEquals("Specifically so identified: position 6.", new IdentifiedAtSentence(datum("position 6")).text());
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
    assertEquals("Signed: 3 January 2000 (sha256:abc).", new SignedSentence(datum("3 January 2000"), datum("sha256:abc")).text());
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
