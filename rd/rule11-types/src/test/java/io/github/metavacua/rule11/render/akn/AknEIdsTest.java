package io.github.metavacua.rule11.render.akn;

import static io.github.metavacua.rule11.render.akn.AknSupport.elements;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The eIds of the Akoma Ntoso that the renderer writes follow the syntax of the OASIS Akoma Ntoso Naming Convention 1.0, section 5.4: {@code [prefix "__"] element_ref
 * ["_" number]}, with the prefix the eId of the element that gives the context (5.4.1), the element's own name or the short one that the convention gives it (5.4.2), and
 * the number that the {@code num} gives, or the count among the elements that have none, or none for an element that is alone of its name (5.4.3). The first tests are of the
 * numbers; the last reads the documents that the renderer writes, with a parser of the syntax that does not use the renderer's own code.
 */
class AknEIdsTest {

  // ------------------------------------------------------------------------------------------------ the number of a numeral

  @ParameterizedTest(name = "{0} is {1}")
  @CsvSource({"(a),a", "(b),b", "(b)(1),1", "(b)(2),2", "(b)(10),10", "(a)(1)(i),i"})
  void theNumberThatALabelGivesIsItsLastDesignatorWithoutParentheses(String label, String number) {
    assertEquals(number, EIds.numberOf(new Numeral.Label(label)));
  }

  @ParameterizedTest(name = "{0}.")
  @CsvSource({"1", "7", "12"})
  void theNumberThatAnItemGivesIsItsNumber(int item) {
    assertEquals(String.valueOf(item), EIds.numberOf(new Numeral.Item(item)));
  }

  // ------------------------------------------------------------------------------------------------ the eIds of the nodes of a context

  /** The element that a node is written as, in a hierarchy of the elements that the main body has. */
  private static final Function<Node, String> HIERARCHY = node -> switch (node.level()) {
    case PART -> "part";
    case SECTION -> "section";
    case SUBSECTION -> "subsection";
    case PARAGRAPH -> "paragraph";
    case DOCUMENT -> throw new IllegalArgumentException("not a node of the main body");
  };

  /** A node that is only what the eIds read: its level and the numeral of its heading, if it has one. */
  private record Placed(Level level, Optional<Heading> heading) implements Node {
    static Placed of(Level level) { return new Placed(level, Optional.empty()); }
    static Placed labelled(Level level, String label) { return new Placed(level, Optional.of(new Heading(Optional.of(new Numeral.Label(label)), List.of()))); }
    static Placed item(Level level, int number) { return new Placed(level, Optional.of(Heading.item(number))); }
    @Override public String id() { return level.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public List<Node> children() { return List.of(); }
    @Override public List<Sentence> sentences() { return List.of(); }
  }

  @Test
  void nodesThatHaveANumeralHaveTheNumberItGivesWhereverTheyStand() {
    assertEquals(List.of("part_b__sec_1", "part_b__sec_2", "part_b__sec_3", "part_b__sec_4"),
        new EIds("part_b").eIdsOf(List.of(Placed.labelled(Level.SECTION, "(b)(1)"), Placed.labelled(Level.SECTION, "(b)(2)"), Placed.labelled(Level.SECTION, "(b)(3)"), Placed.labelled(Level.SECTION, "(b)(4)")), HIERARCHY));
    assertEquals(List.of("para_5", "para_2", "para_9"), new EIds("").eIdsOf(List.of(Placed.item(Level.PARAGRAPH, 5), Placed.item(Level.PARAGRAPH, 2), Placed.item(Level.PARAGRAPH, 9)), HIERARCHY));
    assertEquals(List.of("part_a", "part_b"), new EIds("").eIdsOf(List.of(Placed.labelled(Level.PART, "(a)"), Placed.labelled(Level.PART, "(b)")), HIERARCHY));
  }

  @Test
  void nodesThatHaveNoNumeralAreCountedFromOneAmongTheNodesOfTheirElement() {
    assertEquals(List.of("part_b__sec_3__subsec_1", "part_b__sec_3__subsec_2"), new EIds("part_b__sec_3").eIdsOf(List.of(Placed.of(Level.SUBSECTION), Placed.of(Level.SUBSECTION)), HIERARCHY));
    assertEquals(List.of("subsec_1", "para_1", "subsec_2", "para_2"), new EIds("").eIdsOf(List.of(Placed.of(Level.SUBSECTION), Placed.of(Level.PARAGRAPH), Placed.of(Level.SUBSECTION), Placed.of(Level.PARAGRAPH)), HIERARCHY),
        "the nodes of another element are not counted");
  }

  @Test
  void aNodeThatIsCountedNeverTakesTheNumberOfANodeOfItsElementThatHasANumeral() {
    List<String> eIds = new EIds("").eIdsOf(List.of(Placed.of(Level.PARAGRAPH), Placed.item(Level.PARAGRAPH, 1), Placed.item(Level.PARAGRAPH, 2), Placed.of(Level.PARAGRAPH), Placed.of(Level.SECTION)), HIERARCHY);
    assertEquals(List.of("para_3", "para_1", "para_2", "para_4", "sec_1"), eIds);
  }

  @Test
  void theElementOfANodeIsWhatTheCallerSaysItIsWrittenAs() {
    assertEquals(List.of("blockContainer_a", "blockContainer_b", "blockContainer_1"),
        new EIds("").eIdsOf(List.of(Placed.labelled(Level.PART, "(a)"), Placed.labelled(Level.PART, "(b)"), Placed.of(Level.PART)), node -> "blockContainer"));
  }

  @Test
  void theEIdOfAnElementIsItsContextTwoUnderscoresAndItsNameAndNumber() {
    EIds document = new EIds("");
    assertEquals("part_b", document.within("part", "b"));
    EIds part = new EIds("part_b");
    assertEquals("part_b__heading", part.within("heading"));
    assertEquals("part_b__sec_3", part.within("section", "3"), "a section is sec");
    assertEquals("part_b__sec_3__subsec_2", new EIds("part_b__sec_3").within("subsection", "2"), "a subsection is subsec");
    assertEquals("part_b__sec_3__subsec_2__para_4", new EIds("part_b__sec_3__subsec_2").within("paragraph", "4"), "a paragraph is para");
    assertEquals("part_b__sec_3__subsec_2__para_4__content", new EIds("part_b__sec_3__subsec_2__para_4").within("content"));
  }

  @Test
  void theElementsOfAContextThatHaveNoNumberOfTheirOwnAreCountedInTheContextThatHoldsThem() {
    EIds paragraph = new EIds("part_b__sec_2__para_1");
    assertEquals(List.of("part_b__sec_2__para_1__ref_1", "part_b__sec_2__para_1__ref_2", "part_b__sec_2__para_1__ref_3"), List.of(paragraph.next("ref"), paragraph.next("ref"), paragraph.next("ref")));
    assertEquals("part_b__sec_2__para_2__ref_1", new EIds("part_b__sec_2__para_2").next("ref"), "another context counts again from one");
    assertEquals("ref_1", new EIds("").next("ref"), "an element outside every context has no prefix");
  }

  // ------------------------------------------------------------------------------------------------ the eIds that the renderer writes

  /** The papers whose documents are read: every kind of node, signed and unsigned, and the shape of the repository's own certification with its own metadata. */
  private static Map<String, String> documents() throws IOException {
    Rule11Composer composer = new Rule11Composer();
    AknRenderer fixtures = AknSupport.renderer();
    AknRenderer real = AknSupport.renderer(AknSupport.originalMeta());
    Map<String, String> documents = new java.util.LinkedHashMap<>();
    for (Paper<Frcp11> paper : List.of(Fixtures.everyKind(), Fixtures.signed(Fixtures.everyKind()), Fixtures.smallest(), Fixtures.signed(Fixtures.smallest()),
        AknPapers.noDenialsStated(), AknPapers.existingLawOnly(), AknPapers.everyMode(), AknPapers.evidenceInTheMatter(), AknPapers.certificationShape())) {
      documents.put(paper.id().value(), fixtures.render(composer.compose(paper)));
    }
    documents.put("with the metadata of the repository's own certification", real.render(composer.compose(Fixtures.signed(Fixtures.everyKind()))));
    return documents;
  }

  /** The names that the convention gives (5.4.2) to the elements of a document of Rule 11: the element's own, except these. */
  private static final Map<String, String> SHORT = Map.of("section", "sec", "subsection", "subsec", "paragraph", "para");

  /** The elements that give a context to what they hold: those that are structure, and not inline (5.4.1). */
  private static final Set<String> CONTEXTS = Set.of("part", "section", "subsection", "paragraph", "blockContainer");

  /** The elements of the document that are alone of their name in their context, and have no number (5.4.3). */
  private static final Set<String> ALONE = Set.of("heading", "content");

  /** The elements that must have an eId whenever the document has eIds (5.5.1: those whose attributes are idreq), and that this renderer writes. */
  private static final Set<String> REQUIRED = Set.of("part", "section", "subsection", "paragraph", "blockContainer", "heading", "content", "ref");

  private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9]*");
  private static final Pattern NUMBER = Pattern.compile("[A-Za-z0-9-]+");

  /** The last label of a numeral: after its last parenthesis or without its final dot. */
  private static String lastLabel(String numeral) {
    String stripped = numeral.replaceAll("[).]+$", "");
    return stripped.substring(stripped.lastIndexOf('(') + 1);
  }

  /** The nearest ancestor that gives a context, and has an eId; null if the element is in none. */
  private static Element contextOf(Element element) {
    for (org.w3c.dom.Node n = element.getParentNode(); n instanceof Element e; n = n.getParentNode()) {
      if (CONTEXTS.contains(e.getLocalName()) && e.hasAttribute("eId")) return e;
    }
    return null;
  }

  private static boolean inMeta(Element element) {
    for (org.w3c.dom.Node n = element; n instanceof Element e; n = n.getParentNode()) if (e.getLocalName().equals("meta")) return true;
    return false;
  }

  @Test
  void everyEIdOfTheDocumentsTheRendererWritesHasTheSyntaxOfTheNamingConvention() throws IOException {
    int required = 0;
    int checked = 0;
    for (Map.Entry<String, String> entry : documents().entrySet()) {
      Document dom = AknSupport.parse(entry.getValue());
      String name = entry.getKey();
      Set<String> seen = new HashSet<>();
      for (Element e : elements(dom, "*")) {
        if (inMeta(e)) continue;
        String local = e.getLocalName();
        if (REQUIRED.contains(local)) {
          required++;
          assertTrue(e.hasAttribute("eId"), name + ": a " + local + " has an eId (5.5.1)");
        }
        if (!e.hasAttribute("eId")) continue;
        checked++;
        String eId = e.getAttribute("eId");
        String where = name + ": the eId " + eId + " of a " + local;
        assertTrue(seen.add(eId), where + " is the eId of another element (5.2: uniqueness)");

        String[] segments = eId.split("__", -1);
        String last = segments[segments.length - 1];
        String prefix = String.join("__", List.of(segments).subList(0, segments.length - 1));
        Element context = contextOf(e);
        assertEquals(context == null ? "" : context.getAttribute("eId"), prefix, where + ": the prefix is the eId of the context (5.4.1)");

        int underscore = last.indexOf('_');
        String reference = underscore < 0 ? last : last.substring(0, underscore);
        String number = underscore < 0 ? null : last.substring(underscore + 1);
        assertEquals(SHORT.getOrDefault(local, local), reference, where + ": the element_ref is the element's name (5.4.2)");
        assertTrue(NAME.matcher(reference).matches(), where + ": the element_ref is a name");
        if (ALONE.contains(local)) {
          assertEquals(null, number, where + ": an element that is alone of its name in its context has no number (5.4.3)");
          continue;
        }
        assertTrue(number != null && NUMBER.matcher(number).matches(), where + ": the element has a number (5.4.3)");
        List<Element> nums = AknSupport.children(e, "num");
        if (nums.isEmpty()) {
          assertTrue(number.matches("[1-9][0-9]*"), where + ": an element with no num is counted in Arabic numbers (5.4.3)");
        } else {
          assertEquals(lastLabel(nums.get(0).getTextContent()), number, where + ": the number is that of the num " + nums.get(0).getTextContent() + " (5.4.3)");
        }
      }
    }
    assertTrue(checked > 0, "the eIds were read");
    assertEquals(required, checked, "the elements that have an eId outside the metadata are those whose eId the convention requires, and no others");
  }

  @Test
  void aRefIsCountedInTheContextThatHoldsItInTheOrderOfTheText() throws IOException {
    Document dom = AknSupport.parse(documents().get(AknPapers.certificationShape().id().value()));
    List<String> refs = new ArrayList<>();
    for (Element ref : elements(dom, "ref")) refs.add(ref.getAttribute("eId") + " " + ref.getTextContent());
    assertEquals(List.of(
        "part_b__sec_2__para_1__ref_1 Fixture v. Fixture, 1 F. Supp. 1 (a placeholder)",
        "part_b__sec_3__subsec_1__para_1__ref_1 the matter's findings 1 and 2",
        "part_b__sec_3__subsec_1__para_1__ref_2 the fixture terms (https://example.invalid/terms)",
        "part_b__sec_3__subsec_2__para_2__ref_1 Position 6"), refs);
  }

  @Test
  void theEIdsDependOnThePlaceOfTheElementAndNotOnTheIdOfTheNode() throws IOException {
    Document dom = AknSupport.parse(documents().get(Fixtures.everyKind().id().value()));
    assertEquals("part_b__sec_2__para_1", AknSupport.byGuid(dom, "FX-L1").getAttribute("eId"));
    assertEquals("part_b__sec_3__subsec_2__para_2", AknSupport.byGuid(dom, "FX-F2").getAttribute("eId"));
    assertEquals("part_b__sec_3__subsec_2", AknSupport.byGuid(dom, "b_3_identified").getAttribute("eId"));
    assertFalse(AknSupport.xml(dom).contains("eId=\"FX-"), "no eId is the id of a node");
  }
}
