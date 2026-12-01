package io.github.metavacua.rule11.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.compose.TestPapers;
import io.github.metavacua.rule11.document.DocumentWalk.Placed;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.representations.BeliefDenialParagraph;
import io.github.metavacua.rule11.document.representations.IdentifiedParagraph;
import io.github.metavacua.rule11.document.representations.LegalContentionParagraph;
import io.github.metavacua.rule11.document.representations.SupportedParagraph;
import io.github.metavacua.rule11.document.representations.WarrantedDenialParagraph;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.shared.StructureId;

/**
 * The structure that every composed document has, whatever the paper: its parts, sections, subsections and paragraphs are at levels that nest as the
 * rule's do; every node has an id that is unique in the document; every part, section and subsection has a heading in the rule's words; sentences stand in
 * paragraphs and nowhere else; and every span has text. Checked over the fixtures and over a paper for each alternative and edge of the model.
 */
class DocumentStructureTest {

  private static final Map<String, Document<? extends SignaturePart>> DOCUMENTS = TestPapers.documents();

  /** Which levels a node may have under a node of each level. The identity is a section directly under the document; a signer's paragraph is directly under part (a). */
  private static final Map<Level, Set<Level>> MAY_CONTAIN = Map.of(
      Level.DOCUMENT, EnumSet.of(Level.SECTION, Level.PART),
      Level.PART, EnumSet.of(Level.SECTION, Level.PARAGRAPH),
      Level.SECTION, EnumSet.of(Level.SUBSECTION, Level.PARAGRAPH),
      Level.SUBSECTION, EnumSet.of(Level.PARAGRAPH),
      Level.PARAGRAPH, EnumSet.noneOf(Level.class));

  private static Stream<DynamicTest> forEachDocument(String property, Consumer<Document<? extends SignaturePart>> check) {
    return DOCUMENTS.entrySet().stream().map(e -> dynamicTest(property + ": " + e.getKey(), () -> check.accept(e.getValue())));
  }

  @Test
  void theDocumentsUnderTestAreManyAndOfEveryStateOfThePaper() {
    assertTrue(DOCUMENTS.size() >= 30, "found " + DOCUMENTS.size());
    assertTrue(DOCUMENTS.values().stream().anyMatch(d -> d.signature() instanceof io.github.metavacua.rule11.document.signature.SignedPart));
    assertTrue(DOCUMENTS.values().stream().anyMatch(d -> d.signature() instanceof io.github.metavacua.rule11.document.signature.UnsignedPart));
  }

  @TestFactory
  Stream<DynamicTest> aNodeIsAtALevelThatMayStandUnderItsParentsLevel() {
    return forEachDocument("levels nest", d -> {
      for (Placed p : new DocumentWalk(d).placed()) {
        if (p.parent().isEmpty()) {
          assertEquals(Level.DOCUMENT, p.node().level(), "the root is the document");
        } else {
          Level parent = p.parent().get().level();
          assertTrue(MAY_CONTAIN.get(parent).contains(p.node().level()), p.node().id() + " (" + p.node().level() + ") under " + p.parent().get().id() + " (" + parent + ")");
        }
      }
    });
  }

  @TestFactory
  Stream<DynamicTest> theNameOfEachKindOfNodeSaysItsLevel() {
    return forEachDocument("names say levels", d -> {
      for (Node n : new DocumentWalk(d).nodes()) {
        String type = n.getClass().getSimpleName();
        if (type.equals("Document")) assertEquals(Level.DOCUMENT, n.level());
        else if (type.endsWith("Paragraph")) assertEquals(Level.PARAGRAPH, n.level(), type);
        else if (type.endsWith("Subsection")) assertEquals(Level.SUBSECTION, n.level(), type);
        else if (type.endsWith("Section") || type.equals("Identity")) assertEquals(Level.SECTION, n.level(), type);
        else if (type.endsWith("Part")) assertEquals(Level.PART, n.level(), type);
        else throw new AssertionError(type + " is a kind of node that this test does not know");
      }
    });
  }

  @TestFactory
  Stream<DynamicTest> everyNodeHasAnIdAndNoTwoNodesOfADocumentShareOne() {
    return forEachDocument("unique ids", d -> {
      Set<String> seen = new HashSet<>();
      for (Node n : new DocumentWalk(d).nodes()) assertTrue(seen.add(n.id()), "the id " + n.id() + " is on two nodes");
      assertTrue(seen.contains(d.id()), "the document's own id is the paper's");
    });
  }

  /** The nodes that stand for what the paper holds: its contentions and its denials. */
  private static boolean ofThePaper(Node node) {
    return node instanceof LegalContentionParagraph || node instanceof SupportedParagraph || node instanceof IdentifiedParagraph
        || node instanceof WarrantedDenialParagraph || node instanceof BeliefDenialParagraph;
  }

  @Test
  void theNodesThatAreNotThePapersAreCalledByTheStructureIdsAndEveryStructureIdCallsANodeOfSomeDocument() {
    Set<String> used = new HashSet<>();
    for (Document<? extends SignaturePart> d : DOCUMENTS.values()) {
      for (Node n : new DocumentWalk(d).nodes()) {
        if (n instanceof Document<?> || ofThePaper(n)) {
          assertFalse(StructureId.uses(n.id()), "the id " + n.id() + " is the paper's or a contention's or a denial's, and the structure uses it for a node of its own");
        } else {
          assertTrue(StructureId.uses(n.id()), "the id " + n.id() + " is that of a node of the structure, and StructureId does not list it");
          used.add(n.id());
        }
      }
    }
    for (StructureId id : StructureId.values()) assertTrue(used.contains(id.value()), id.value() + " is the id of no node of any document under test");
    assertTrue(used.contains(StructureId.signer(1)) && used.contains(StructureId.signer(2)), "the paragraph of each signer");
  }

  @TestFactory
  Stream<DynamicTest> aDocumentWhoseIdIsTheIdOfOneOfItsNodesIsRefused() {
    return forEachDocument("distinct ids", d -> {
      for (String taken : List.of("identity", "a", "b", "b_2")) {
        IllegalArgumentException e = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
            () -> new Document<>(taken, d.identity(), d.signature(), d.representations()), "the document of a paper called " + taken + " has a node of that id");
        assertTrue(e.getMessage().contains("two nodes of the document have the id '" + taken + "'"), e.getMessage());
      }
    });
  }

  @TestFactory
  Stream<DynamicTest> theDescendantsOfTheDocumentAreItselfAndThenEachChildWithAllThatItHoldsInDocumentOrder() {
    return forEachDocument("descendants", d -> {
      List<String> expected = new ArrayList<>();
      idsInDocumentOrder(d, expected);
      assertEquals(expected, d.descendants().map(Node::id).toList());
      assertEquals(d.id(), d.descendants().findFirst().orElseThrow().id());
    });
  }

  /** The ids of a node and of all that it holds, by plain recursion: the node, then each child with all that it holds. */
  private static void idsInDocumentOrder(Node node, List<String> into) {
    into.add(node.id());
    for (Node child : node.children()) idsInDocumentOrder(child, into);
  }

  @TestFactory
  Stream<DynamicTest> everyPartSectionAndSubsectionHasAHeadingAndOnlyTheNumberedParagraphsHaveOne() {
    Set<String> numbered = Set.of("LegalContentionParagraph", "SupportedParagraph", "IdentifiedParagraph", "WarrantedDenialParagraph", "BeliefDenialParagraph");
    return forEachDocument("headings", d -> {
      for (Node n : new DocumentWalk(d).nodes()) {
        switch (n.level()) {
          case DOCUMENT -> assertTrue(n.heading().isEmpty(), "the document has no heading of its own: the title is the identity's");
          case PART, SECTION, SUBSECTION -> assertEquals(!n.id().equals("b_lead"), n.heading().isPresent(), n.id() + ": the lead-in of (b), which the rule gives no caption, is the one that has no heading");
          case PARAGRAPH -> assertEquals(numbered.contains(n.getClass().getSimpleName()), n.heading().isPresent(), n.getClass().getSimpleName() + " " + n.id());
        }
      }
    });
  }

  @TestFactory
  Stream<DynamicTest> theHeadingsOfThePartsSectionsAndSubsectionsAreTheRulesOwnCaptionsAndWords() {
    Map<String, String> expected = Map.of(
        "a", "(a) Signature",
        "b", "(b) Representations to the Court",
        "b_1", "(b)(1) Not being presented for any improper purpose",
        "b_2", "(b)(2) Claims, defenses, and other legal contentions",
        "b_3", "(b)(3) Factual contentions",
        "b_4", "(b)(4) Denials of factual contentions",
        "b_3_supported", "Evidentiary support",
        "b_3_identified", "Specifically so identified",
        "b_4_warranted", "Warranted on the evidence",
        "b_4_identified", "Specifically so identified");
    return forEachDocument("rule's words in headings", d -> {
      for (Node n : new DocumentWalk(d).nodes()) {
        if (expected.containsKey(n.id())) assertEquals(expected.get(n.id()), n.heading().orElseThrow().text(), n.id());
      }
    });
  }

  @TestFactory
  Stream<DynamicTest> sentencesStandInParagraphsAndNowhereElse() {
    return forEachDocument("sentences only in paragraphs", d -> {
      for (Node n : new DocumentWalk(d).nodes()) {
        if (n.level() == Level.PARAGRAPH) {
          assertFalse(n.sentences().isEmpty(), "the paragraph " + n.id() + " has no sentence");
          assertTrue(n.children().isEmpty(), "the paragraph " + n.id() + " has a child");
        } else {
          assertTrue(n.sentences().isEmpty(), n.id() + " holds a sentence and is not a paragraph");
        }
      }
    });
  }

  @TestFactory
  Stream<DynamicTest> theIdentityThenSubdivisionAThenSubdivisionBInTheRulesOrderAndBsLeadInAndFourParagraphsInOrder() {
    return forEachDocument("order", d -> {
      assertEquals(List.of("identity", "a", "b"), d.children().stream().map(Node::id).toList());
      assertEquals(List.of("b_lead", "b_1", "b_2", "b_3", "b_4"), d.representations().children().stream().map(Node::id).toList());
    });
  }

  @TestFactory
  Stream<DynamicTest> theLeadInIsTheFirstThingInBInTheRulesWordsOnlyAndTheAccountOfTheInquiryFollowsIt() {
    String lead = "By presenting to the court a pleading, written motion, or other paper—whether by signing, filing, submitting, or later advocating it—an attorney or "
        + "unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:";
    return forEachDocument("the lead-in", d -> {
      var section = d.representations().leadIn();
      assertEquals(List.of(lead), section.leadIn().sentences().stream().map(Sentence::text).toList());
      for (Clause clause : section.leadIn().leadIn().clauses()) {
        for (Span span : clause.spans()) assertTrue(span instanceof RuleSpan || span instanceof Punctuation, "the lead-in holds the rule's words and punctuation only: " + span);
      }
      assertEquals(section.inquiry().isPresent() ? List.of("b_lead_1", "b_lead_2") : List.of("b_lead_1"), section.children().stream().map(Node::id).toList());
      assertTrue(section.sentences().isEmpty() && section.heading().isEmpty());
    });
  }

  @TestFactory
  Stream<DynamicTest> paragraphsOfOneSectionOrSubsectionAreNumberedInIncreasingOrder() {
    return forEachDocument("numbers increase", d -> {
      for (Node n : new DocumentWalk(d).nodes()) {
        List<Integer> numbers = new ArrayList<>();
        for (Node child : n.children()) {
          if (child.level() == Level.PARAGRAPH && child.heading().flatMap(Heading::numeral).isPresent()) {
            String text = child.heading().get().numeral().get().text();
            numbers.add(Integer.parseInt(text.substring(0, text.length() - 1)));
          }
        }
        for (int i = 1; i < numbers.size(); i++) assertTrue(numbers.get(i - 1) < numbers.get(i), n.id() + " numbers its paragraphs " + numbers);
      }
    });
  }

  @TestFactory
  Stream<DynamicTest> everySentenceHasClausesEveryClauseHasSpansAndEverySpanHasText() {
    return forEachDocument("spans", d -> {
      DocumentWalk walk = new DocumentWalk(d);
      assertFalse(walk.sentences().isEmpty());
      for (Sentence s : walk.sentences()) {
        assertTrue(s.clauses().size() >= 1);
        for (Clause c : s.clauses()) assertTrue(c.spans().size() >= 1);
        assertFalse(s.text().isEmpty());
      }
      for (Span span : walk.spans()) assertFalse(span.text().isEmpty(), "an empty span");
    });
  }
}
