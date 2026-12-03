package io.github.metavacua.rule11.render.akn;

import static io.github.metavacua.rule11.render.akn.AknSupport.children;
import static io.github.metavacua.rule11.render.akn.AknSupport.elements;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The identification of a document ({@code meta/identification}) is derived from the paper by the OASIS Akoma Ntoso Naming Convention 1.0 (sections 4.5 to 4.8):
 * the paper, and each selection of it, is a Work, an Expression and a Manifestation of its own, with IRIs of the form that the convention gives.
 */
class AknIdentificationTest {

  private final Rule11Composer composer = new Rule11Composer();
  private final AknRenderer renderer = AknSupport.renderer();

  private Document dom(Paper<Frcp11> paper) { return AknSupport.parse(renderer.render(composer.compose(paper))); }

  /** The {@code value} of the one element of the level with the name. */
  private static String value(Document dom, String level, String name) {
    Element container = elements(dom, level).get(0);
    return children(container, name).get(0).getAttribute("value");
  }

  private static Element level(Document dom, String level) { return elements(dom, level).get(0); }

  // ------------------------------------------------------------------------------------------------ what the identification is

  @Test
  void theWorkIsTheCountryTheTypeTheSubtypeTheAuthorTheDateAndTheNumberOfThePaper() {
    Document dom = dom(Fixtures.everyKind());
    assertEquals("/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX1", value(dom, "FRBRWork", "FRBRuri"));
    assertEquals("/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX1/!main", value(dom, "FRBRWork", "FRBRthis"));
    assertEquals("us", value(dom, "FRBRWork", "FRBRcountry"));
    assertEquals("FX1", value(dom, "FRBRWork", "FRBRnumber"));
    assertEquals("2000-01-01", children(level(dom, "FRBRWork"), "FRBRdate").get(0).getAttribute("date"));
  }

  @Test
  void theExpressionAddsTheLanguageAndTheDateOfItsVersion() {
    Document dom = dom(Fixtures.everyKind());
    assertEquals("/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX1/eng@2000-01-01", value(dom, "FRBRExpression", "FRBRuri"));
    assertEquals("/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX1/eng@2000-01-01/!main", value(dom, "FRBRExpression", "FRBRthis"));
    assertEquals("eng", children(level(dom, "FRBRExpression"), "FRBRlanguage").get(0).getAttribute("language"));
    assertEquals("2000-01-01", children(level(dom, "FRBRExpression"), "FRBRdate").get(0).getAttribute("date"));
  }

  @Test
  void theManifestationIsThePackageAndItsMainComponentIsTheXmlFile() {
    Document dom = dom(Fixtures.everyKind());
    assertEquals("/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX1/eng@2000-01-01.akn", value(dom, "FRBRManifestation", "FRBRuri"));
    assertEquals("/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX1/eng@2000-01-01/!main.xml", value(dom, "FRBRManifestation", "FRBRthis"));
    assertEquals("xml", value(dom, "FRBRManifestation", "FRBRformat"));
    assertEquals("2000-01-01", children(level(dom, "FRBRManifestation"), "FRBRdate").get(0).getAttribute("date"));
  }

  @Test
  void everyLevelHasTheProponentAsItsAuthorAndTheIdentificationIsTheirs() {
    Document dom = dom(Fixtures.everyKind());
    assertEquals("#proponent", elements(dom, "identification").get(0).getAttribute("source"));
    for (String name : List.of("FRBRWork", "FRBRExpression", "FRBRManifestation")) {
      Element author = children(level(dom, name), "FRBRauthor").get(0);
      assertEquals("#proponent", author.getAttribute("href"), name);
      assertEquals("#author", author.getAttribute("as"), name);
      assertEquals("Generation", children(level(dom, name), "FRBRdate").get(0).getAttribute("name"), name);
    }
  }

  @Test
  void theElementsOfALevelAreInTheOrderOfTheSchema() {
    Document dom = dom(Fixtures.everyKind());
    assertEquals(List.of("FRBRthis", "FRBRuri", "FRBRdate", "FRBRauthor", "FRBRcountry", "FRBRnumber"), children(level(dom, "FRBRWork")).stream().map(Element::getLocalName).toList());
    assertEquals(List.of("FRBRthis", "FRBRuri", "FRBRdate", "FRBRauthor", "FRBRlanguage"), children(level(dom, "FRBRExpression")).stream().map(Element::getLocalName).toList());
    assertEquals(List.of("FRBRthis", "FRBRuri", "FRBRdate", "FRBRauthor", "FRBRformat"), children(level(dom, "FRBRManifestation")).stream().map(Element::getLocalName).toList());
  }

  @Test
  void theDocNameIsTheSubtypeOfTheWork() {
    Document dom = dom(Fixtures.everyKind());
    assertEquals(FrbrIdentity.SUBTYPE, elements(dom, "doc").get(0).getAttribute("name"));
    assertTrue(value(dom, "FRBRWork", "FRBRuri").contains("/doc/" + FrbrIdentity.SUBTYPE + "/"), "the type of the document is the element below akomaNtoso, and its name is the subtype");
  }

  // ------------------------------------------------------------------------------------------------ each paper has its own

  @Test
  void eachPaperHasIrisOfItsOwnAtEveryLevel() throws IOException {
    List<Paper<Frcp11>> papers = List.of(Fixtures.everyKind(), Fixtures.smallest(), AknPapers.noDenialsStated(), AknPapers.existingLawOnly(), AknPapers.everyMode());
    Set<String> iris = new HashSet<>();
    for (Paper<Frcp11> paper : papers) {
      Document dom = dom(paper);
      for (String level : List.of("FRBRWork", "FRBRExpression", "FRBRManifestation")) {
        assertTrue(iris.add(value(dom, level, "FRBRuri")), "the IRI of the " + level + " of " + paper.id() + " is another paper's");
        assertTrue(iris.add(value(dom, level, "FRBRthis")), "the IRI of the component of the " + level + " of " + paper.id() + " is another paper's");
      }
    }
    assertEquals(papers.size() * 6, iris.size());
  }

  @Test
  void aSelectionOfAPaperIsAnotherPaperWithAnIdOfItsOwnAndSoWithIrisOfItsOwn() {
    UnsignedPaper<Frcp11> unsigned = Fixtures.everyKind();
    UnsignedPaper<Frcp11> selection = unsigned.restrictedTo(new PaperId("FX1-on-the-record"), Statement.of("A selection of the fixture"), Fixtures.factIds(unsigned));
    Document paper = dom(unsigned);
    Document chosen = dom(selection);
    assertEquals("/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX1-on-the-record", value(chosen, "FRBRWork", "FRBRuri"));
    for (String level : List.of("FRBRWork", "FRBRExpression", "FRBRManifestation")) assertNotEquals(value(paper, level, "FRBRuri"), value(chosen, level, "FRBRuri"), level);
  }

  @Test
  void theIdentificationOfTheOriginalThatTheMetadataWasReadFromIsNotCarried() throws IOException {
    Document dom = AknSupport.parse(AknSupport.renderer(AknSupport.originalMeta()).render(composer.compose(Fixtures.everyKind())));
    assertEquals(1, elements(dom, "identification").size());
    assertEquals(1, elements(dom, "FRBRWork").size());
    assertEquals("/akn/us/doc/rule-11-certification/mclean/2000-01-01/FX1", value(dom, "FRBRWork", "FRBRuri"), "the author is the proponent that the options name, whoever the original names");
  }

  // ------------------------------------------------------------------------------------------------ the form that the Naming Convention gives

  private static final String ID = "[A-Za-z0-9][A-Za-z0-9._-]*";
  private static final String DATE = "\\d{4}-\\d{2}-\\d{2}";
  private static final Pattern WORK = Pattern.compile("/akn/[a-z]{2}/doc/" + ID + "(/" + ID + ")?/" + DATE + "/" + ID);

  @Test
  void everyIriIsAGlobalIriOfTheFormThatTheConventionGivesWithTheComponentIntroducedByABangMain() {
    Document dom = dom(Fixtures.everyKind());
    String work = value(dom, "FRBRWork", "FRBRuri");
    String expression = value(dom, "FRBRExpression", "FRBRuri");
    assertTrue(WORK.matcher(work).matches(), work);
    assertTrue(Pattern.compile(Pattern.quote(work) + "/[a-z]{3}@" + DATE).matcher(expression).matches(), expression);
    assertEquals(work + "/!main", value(dom, "FRBRWork", "FRBRthis"));
    assertEquals(expression + "/!main", value(dom, "FRBRExpression", "FRBRthis"));
    assertEquals(expression + ".akn", value(dom, "FRBRManifestation", "FRBRuri"));
    assertEquals(expression + "/!main.xml", value(dom, "FRBRManifestation", "FRBRthis"));
    for (String name : List.of("FRBRWork", "FRBRExpression", "FRBRManifestation")) {
      assertTrue(value(dom, name, "FRBRuri").startsWith("/akn/"), "a global IRI starts with a slash and the akn prefix");
      assertFalse(value(dom, name, "FRBRthis").contains("/main/") || value(dom, name, "FRBRthis").endsWith("/main"), "a component is introduced by '/!main', not '/main'");
    }
  }

  // ------------------------------------------------------------------------------------------------ the value type

  @Test
  void theIdentificationIsAFunctionOfTheDocumentAndTheAuthor() {
    var document = composer.compose(Fixtures.everyKind());
    FrbrIdentity id = FrbrIdentity.of(document, Optional.of(new MetaReference("mclean")));
    assertEquals(new FrbrIdentity("FX1", LocalDate.of(2000, 1, 1), LocalDate.of(2000, 1, 1), Optional.of(new MetaReference("mclean"))), id);
    assertEquals("/akn/us/doc/rule-11-certification/mclean/2000-01-01/FX1", id.workUri());
    assertEquals("/akn/us/doc/rule-11-certification/mclean/2000-01-01/FX1/eng@2000-01-01.akn", id.manifestationUri());
  }

  @Test
  void withoutAnAuthorTheEmanatingActorIsLeftOutAndSoIsTheAuthorOfEachLevelWhichTheSchemaThenRefuses() {
    var document = composer.compose(Fixtures.everyKind());
    assertEquals("/akn/us/doc/rule-11-certification/2000-01-01/FX1", FrbrIdentity.of(document, Optional.empty()).workUri());
    AknRenderer without = new AknRenderer(AknSupport.metaXml(), new AknOptions(link -> link));
    String xml = without.render(document);
    assertFalse(xml.contains("FRBRauthor"), xml);
    assertFalse(AknXsd.errors(xml).isEmpty(), "the schema requires an author at every level, and the renderer does not make one up");
  }

  @Test
  void theNumberIsAnIdentifierAndTheDatesAreDates() {
    LocalDate date = LocalDate.of(2000, 1, 1);
    assertThrows(NullPointerException.class, () -> new FrbrIdentity("FX1", null, date, Optional.empty()));
    assertThrows(NullPointerException.class, () -> new FrbrIdentity("FX1", date, null, Optional.empty()));
    assertThrows(NullPointerException.class, () -> new FrbrIdentity("FX1", date, date, null));
    assertThrows(IllegalArgumentException.class, () -> new FrbrIdentity("not an id", date, date, Optional.empty()));
  }
}
