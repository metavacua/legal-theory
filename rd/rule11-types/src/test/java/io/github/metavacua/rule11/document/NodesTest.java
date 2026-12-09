package io.github.metavacua.rule11.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.representations.BeliefDenialParagraph;
import io.github.metavacua.rule11.document.representations.BeliefSentence;
import io.github.metavacua.rule11.document.representations.DenialsBody;
import io.github.metavacua.rule11.document.representations.DenialsSection;
import io.github.metavacua.rule11.document.representations.DerivationSentence;
import io.github.metavacua.rule11.document.representations.IdentifiedAtSentence;
import io.github.metavacua.rule11.document.representations.IdentifiedParagraph;
import io.github.metavacua.rule11.document.representations.InquiryAccountParagraph;
import io.github.metavacua.rule11.document.representations.InquiryAccountSentence;
import io.github.metavacua.rule11.document.representations.LeadInParagraph;
import io.github.metavacua.rule11.document.representations.LeadInSection;
import io.github.metavacua.rule11.document.representations.LeadInSentence;
import io.github.metavacua.rule11.document.representations.LegalContentionParagraph;
import io.github.metavacua.rule11.document.representations.LikelySentence;
import io.github.metavacua.rule11.document.representations.PlanSentence;
import io.github.metavacua.rule11.document.representations.SpecificSentence;
import io.github.metavacua.rule11.document.representations.SupportSentence;
import io.github.metavacua.rule11.document.representations.SupportedParagraph;
import io.github.metavacua.rule11.document.representations.WarrantPart;
import io.github.metavacua.rule11.document.representations.WarrantedDenialParagraph;
import io.github.metavacua.rule11.document.representations.WarrantedDenialsSubsection;
import io.github.metavacua.rule11.document.representations.WarrantedOnEvidenceSentence;
import io.github.metavacua.rule11.document.representations.BeliefDenialsSubsection;
import io.github.metavacua.rule11.document.representations.ExistingLawSentence;
import io.github.metavacua.rule11.document.representations.ExistingLawWarrant;
import io.github.metavacua.rule11.document.representations.ArgumentSentence;
import io.github.metavacua.rule11.document.representations.ArgumentWarrant;
import io.github.metavacua.rule11.document.representations.Mode;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The kinds of node of a document, built by hand: the defaults that make a node a part, a section, a subsection or a paragraph; the invariants of the
 * records that are nodes; and the numbered paragraphs, whose number must be at least one.
 */
class NodesTest {

  private static final Origin ORIGIN = new Origin("X1", "text");

  private static Content content(String text) { return new Content(Statement.of(text), ORIGIN); }

  private static StatementSentence statement(String text) { return new StatementSentence(content(text)); }

  private static Datum datum(String text) { return Datum.of(text, ORIGIN); }

  // ------------------------------------------------------------------------------------------------ the four kinds of node

  /** A paragraph, a part, a section and a subsection that add nothing to what the interfaces give them. */
  private record BareParagraph(String id) implements Paragraph {
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Sentence> sentences() { return List.of(statement("s")); }
  }

  private record BarePart(String id) implements Part {
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Node> children() { return List.of(new BareParagraph("p")); }
  }

  private record BareSection(String id) implements Section {
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Node> children() { return List.of(new BareParagraph("p")); }
  }

  private record BareSubsection(String id) implements Subsection {
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Node> children() { return List.of(new BareParagraph("p")); }
  }

  @Test
  void theDescendantsOfANodeAreItselfAndThenAllThatItHoldsInOrder() {
    BareParagraph paragraph = new BareParagraph("p");
    assertEquals(List.of(paragraph), paragraph.descendants().toList(), "a paragraph holds no node");
    BarePart part = new BarePart("part");
    assertEquals(List.of(part, paragraph), part.descendants().toList());
    assertEquals(List.of("part", "p"), part.descendants().map(Node::id).toList());
  }

  @Test
  void aParagraphHoldsSentencesAndNoNodes() {
    BareParagraph p = new BareParagraph("p");
    assertEquals(Level.PARAGRAPH, p.level());
    assertEquals(List.of(), p.children());
    assertEquals(1, p.sentences().size());
  }

  @Test
  void aPartASectionAndASubsectionHoldNodesAndNoSentences() {
    assertEquals(Level.PART, new BarePart("a").level());
    assertEquals(Level.SECTION, new BareSection("s").level());
    assertEquals(Level.SUBSECTION, new BareSubsection("u").level());
    for (Node n : List.of(new BarePart("a"), new BareSection("s"), new BareSubsection("u"))) {
      assertEquals(List.of(), n.sentences(), n.level() + " holds no sentence");
      assertEquals(1, n.children().size());
    }
  }

  // ------------------------------------------------------------------------------------------------ the lead-in of (b)

  @Test
  void theLeadInSectionHoldsTheParagraphOfTheRulesWordsThenTheAccountOfTheInquiryIfThereIsOneAndHasNoNumberAndNoHeading() {
    LeadInParagraph leadIn = new LeadInParagraph(new LeadInSentence());
    InquiryAccountParagraph account = new InquiryAccountParagraph(new InquiryAccountSentence(content("The signer read the record")));
    LeadInSection without = new LeadInSection(leadIn, Optional.empty());
    LeadInSection with = new LeadInSection(leadIn, Optional.of(account));
    assertEquals(List.of(leadIn), without.children());
    assertEquals(List.of(leadIn, account), with.children());
    for (LeadInSection section : List.of(without, with)) {
      assertEquals(Level.SECTION, section.level());
      assertEquals("b_lead", section.id());
      assertEquals(Optional.empty(), section.heading());
      assertEquals(List.of(), section.sentences());
    }
    assertEquals("b_lead_1", leadIn.id());
    assertEquals("b_lead_2", account.id());
    for (Paragraph p : List.of(leadIn, account)) {
      assertEquals(Level.PARAGRAPH, p.level());
      assertEquals(Optional.empty(), p.heading());
      assertEquals(List.of(), p.children());
      assertEquals(1, p.sentences().size());
    }
    assertThrows(NullPointerException.class, () -> new LeadInSection(null, Optional.empty()));
    assertThrows(NullPointerException.class, () -> new LeadInSection(leadIn, null));
  }

  // ------------------------------------------------------------------------------------------------ an identified contention

  @Test
  void anIdentifiedParagraphHoldsItsContentionAndThenOnlyWhatTheSignerStatesInTheOrderSpecificLikelyPlanAndWhereItIsMade() {
    StatementSentence contention = statement("the contention");
    SpecificSentence specific = new SpecificSentence(content("what"));
    LikelySentence likely = new LikelySentence(content("why"));
    PlanSentence plan = new PlanSentence(content("how"));
    IdentifiedAtSentence at = new IdentifiedAtSentence(datum("Position 6"));
    assertEquals(List.of(contention, specific, likely, plan, at),
        new IdentifiedParagraph("F1", 1, contention, Optional.of(specific), Optional.of(likely), Optional.of(plan), Optional.of(at)).sentences());
    assertEquals(List.of(contention), new IdentifiedParagraph("F1", 1, contention, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()).sentences(),
        "the contention's own sentence is the identification, and nothing is said twice");
    assertEquals(List.of(contention, at), new IdentifiedParagraph("F1", 1, contention, Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(at)).sentences());
    assertEquals(List.of(contention, likely, plan), new IdentifiedParagraph("F1", 1, contention, Optional.empty(), Optional.of(likely), Optional.of(plan), Optional.empty()).sentences());
  }

  @Test
  void aSupportedParagraphHoldsItsContentionItsSupportAndTheMeansOfDerivationOfEachItemThatHasOneAndNothingElse() {
    StatementSentence contention = statement("the contention");
    SupportSentence support = new SupportSentence(List.of(datum("e")));
    DerivationSentence first = new DerivationSentence(content("Query: SELECT 1;"));
    DerivationSentence second = new DerivationSentence(content("Queries:\nSELECT 2;\nSELECT 3;"));
    assertEquals(List.of(contention, support), new SupportedParagraph("F1", 1, contention, support, List.of()).sentences());
    assertEquals(List.of(contention, support, first, second), new SupportedParagraph("F1", 1, contention, support, List.of(first, second)).sentences());
  }

  @Test
  void aWarrantedDenialParagraphHoldsItsDenialItsBasisAndTheMeansOfDerivationOfEachItemThatHasOneAndNothingElse() {
    StatementSentence denial = statement("the denial");
    WarrantedOnEvidenceSentence basis = new WarrantedOnEvidenceSentence(List.of(datum("e")));
    DerivationSentence derivation = new DerivationSentence(content("Query: SELECT 1;"));
    assertEquals(List.of(denial, basis), new WarrantedDenialParagraph("D1", 1, denial, basis, List.of()).sentences());
    assertEquals(List.of(denial, basis, derivation), new WarrantedDenialParagraph("D1", 1, denial, basis, List.of(derivation)).sentences());
    assertThrows(NullPointerException.class, () -> new WarrantedDenialParagraph("D1", 1, denial, basis, null));
    assertThrows(NullPointerException.class, () -> new SupportedParagraph("F1", 1, statement("c"), new SupportSentence(List.of(datum("e"))), null));
  }

  // ------------------------------------------------------------------------------------------------ the body of (b)(4)

  @Test
  void aPaperThatListsDenialsListsAtLeastOneSubsectionAndPutsTheOnesOnTheEvidenceFirst() {
    WarrantedDenialsSubsection warranted = new WarrantedDenialsSubsection(List.of(new WarrantedDenialParagraph("D1", 1, statement("d"), new WarrantedOnEvidenceSentence(List.of(datum("e"))), List.of())));
    BeliefDenialsSubsection belief = new BeliefDenialsSubsection(List.of(new BeliefDenialParagraph("D2", 2, statement("d"), new BeliefSentence(content("b")))));
    assertEquals(List.of(warranted, belief), new DenialsBody.Listed(Optional.of(warranted), Optional.of(belief)).children());
    assertEquals(List.of(warranted), new DenialsBody.Listed(Optional.of(warranted), Optional.empty()).children());
    assertEquals(List.of(belief), new DenialsBody.Listed(Optional.empty(), Optional.of(belief)).children());
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new DenialsBody.Listed(Optional.empty(), Optional.empty()));
    assertTrue(e.getMessage().contains("at least one"), e.getMessage());
    assertEquals(List.of(), new DenialsBody.Empty().children());
  }

  @Test
  void theDenialsSectionHoldsWhateverItsBodyHolds() {
    assertEquals(List.of(), new DenialsSection(new DenialsBody.Empty()).children());
    DenialsBody stated = new DenialsBody.Stated(new io.github.metavacua.rule11.document.representations.NoDenialsParagraph(statement("none")));
    assertEquals(stated.children(), new DenialsSection(stated).children());
    assertEquals("b_4", new DenialsSection(stated).id());
  }

  // ------------------------------------------------------------------------------------------------ numbered paragraphs

  @Test
  void aNumberedParagraphsHeadingIsItsNumberAndAFullStopAndTheLegalOneAddsItsTitle() {
    LegalContentionParagraph legal = new LegalContentionParagraph("L1", 3, Optional.of(content("A title")), statement("c"), List.of(new ExistingLawWarrant(new ExistingLawSentence(List.of(datum("a"))))));
    assertEquals("3. A title", legal.heading().orElseThrow().text());
    assertEquals("3.", new LegalContentionParagraph("L1", 3, Optional.empty(), statement("c"), legal.warrants()).heading().orElseThrow().text());
    assertEquals("7.", new SupportedParagraph("F1", 7, statement("c"), new SupportSentence(List.of(datum("e"))), List.of()).heading().orElseThrow().text());
    assertEquals("8.", new IdentifiedParagraph("F2", 8, statement("c"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()).heading().orElseThrow().text());
    assertEquals("9.", new WarrantedDenialParagraph("D1", 9, statement("c"), new WarrantedOnEvidenceSentence(List.of(datum("e"))), List.of()).heading().orElseThrow().text());
    assertEquals("10.", new BeliefDenialParagraph("D2", 10, statement("c"), new BeliefSentence(content("b"))).heading().orElseThrow().text());
  }

  @Test
  void aNumberedParagraphIsNumberedFromOneAndIsRefusedWhereItIsMadeAsTheDomainsContentionsAre() {
    var legal = List.<WarrantPart>of(new ExistingLawWarrant(new ExistingLawSentence(List.of(datum("a")))));
    for (int bad : new int[] {0, -1, Integer.MIN_VALUE}) {
      assertThrows(IllegalArgumentException.class, () -> new LegalContentionParagraph("L1", bad, Optional.empty(), statement("c"), legal));
      assertThrows(IllegalArgumentException.class, () -> new SupportedParagraph("F1", bad, statement("c"), new SupportSentence(List.of(datum("e"))), List.of()));
      assertThrows(IllegalArgumentException.class, () -> new IdentifiedParagraph("F1", bad, statement("c"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()));
      assertThrows(IllegalArgumentException.class, () -> new WarrantedDenialParagraph("D1", bad, statement("c"), new WarrantedOnEvidenceSentence(List.of(datum("e"))), List.of()));
      assertThrows(IllegalArgumentException.class, () -> new BeliefDenialParagraph("D1", bad, statement("c"), new BeliefSentence(content("b"))));
    }
    IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, () -> new BeliefDenialParagraph("D1", 0, statement("c"), new BeliefSentence(content("b"))));
    assertTrue(refused.getMessage().contains("numbered from 1: 0"), refused.getMessage());
    assertEquals("1.", new BeliefDenialParagraph("D1", 1, statement("c"), new BeliefSentence(content("b"))).heading().orElseThrow().text());
  }

  @Test
  void theIdOfAParagraphIsAnIdentifier() {
    assertThrows(IllegalArgumentException.class, () -> new SupportedParagraph("a b", 1, statement("c"), new SupportSentence(List.of(datum("e"))), List.of()));
    assertThrows(IllegalArgumentException.class, () -> new IdentifiedParagraph("", 1, statement("c"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()));
    assertThrows(IllegalArgumentException.class, () -> new WarrantedDenialParagraph("-D", 1, statement("c"), new WarrantedOnEvidenceSentence(List.of(datum("e"))), List.of()));
    assertThrows(IllegalArgumentException.class, () -> new BeliefDenialParagraph("D 1", 1, statement("c"), new BeliefSentence(content("b"))));
    assertThrows(IllegalArgumentException.class, () -> new Document<>("a b", null, null, null));
  }

  // ------------------------------------------------------------------------------------------------ warrants

  @Test
  void aWarrantPartHoldsTheSentencesInWhichThePaperStatesIt() {
    ExistingLawSentence existing = new ExistingLawSentence(List.of(datum("a")));
    assertEquals(List.of(existing), new ExistingLawWarrant(existing).sentences());
    ArgumentSentence argument = new ArgumentSentence(content("an argument"));
    var anchors = new io.github.metavacua.rule11.document.representations.AnchorsSentence(List.of(datum("b")));
    assertEquals(List.of(argument), new ArgumentWarrant(Mode.EXTENDING, argument, Optional.empty()).sentences());
    assertEquals(List.of(argument, anchors), new ArgumentWarrant(Mode.REVERSING, argument, Optional.of(anchors)).sentences());
  }

  @Test
  void aLegalContentionParagraphHoldsItsContentionThenTheSentencesOfEachWarrantInOrder() {
    ExistingLawSentence existing = new ExistingLawSentence(List.of(datum("a")));
    ArgumentSentence argument = new ArgumentSentence(content("an argument"));
    LegalContentionParagraph p = new LegalContentionParagraph("L1", 1, Optional.empty(), statement("the contention"),
        List.of(new ExistingLawWarrant(existing), new ArgumentWarrant(Mode.MODIFYING, argument, Optional.empty())));
    assertEquals(List.of(statement("the contention"), existing, argument), p.sentences());
    assertTrue(!p.establishesNewLaw());
    assertTrue(new LegalContentionParagraph("L1", 1, Optional.empty(), statement("c"),
        List.of(new ArgumentWarrant(Mode.ESTABLISHING_NEW_LAW, argument, Optional.empty()))).establishesNewLaw());
  }
}
