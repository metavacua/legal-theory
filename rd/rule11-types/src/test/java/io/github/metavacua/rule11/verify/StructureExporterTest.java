package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.Part;
import io.github.metavacua.rule11.document.Punctuation;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.Subsection;

/**
 * The exporter and the writers, on small types of their own, so that what they do with {@code Optional}, {@code List} (zero or more, or one or more where the constructor says so), a sealed interface,
 * a group and a type parameter is tested apart from the committed grammar (which a defect in the exporter would change along with the types it is read from).
 */
class StructureExporterTest {

  // ---------------------------------------------------------------------------------------------------- the toy types

  record SentA() implements Sentence { @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); } }
  record SentB() implements Sentence { @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); } }
  record SentC() implements Sentence { @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); } }
  record SentD() implements Sentence { @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); } }
  record SentE() implements Sentence { @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); } }
  record SentF() implements Sentence { @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); } }
  record SentG() implements Sentence { @Override public List<Clause> clauses() { return List.of(Clause.of(Punctuation.STOP)); } }

  /** A choice of groups: exactly one of two things that a paragraph may hold. */
  sealed interface Warrant permits Existing, Argument { }
  record Existing(SentD d) implements Warrant { }
  record Argument(SentE e, Optional<SentF> f) implements Warrant { }

  /** A group that is not a choice. */
  record Pair(SentG g) { }

  record Para(String id, int number, SentA first, Optional<SentB> maybe, List<SentC> many, List<Warrant> warrants, List<Pair> pairs) implements Paragraph {
    Para {
      if (warrants.isEmpty() || pairs.isEmpty()) throw new IllegalArgumentException("the warrants and the pairs are one or more");
    }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Sentence> sentences() { return List.of(); }
  }

  record Sec(String id, Para one, Optional<Para> maybe, List<Para> many, List<Para> some) implements Section {
    Sec {
      if (some.isEmpty()) throw new IllegalArgumentException("some is one or more");
    }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }

  sealed interface Sig extends Section permits SigA, SigB { }
  record SigA(Para p) implements Sig {
    @Override public String id() { return "a"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }
  record SigB(Para p) implements Sig {
    @Override public String id() { return "b"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }
  record Root<P extends Sig>(Sec first, P signature) implements Part {
    @Override public String id() { return "root"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }

  record OpenSentence(Sentence s) implements Paragraph {
    @Override public String id() { return "x"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Sentence> sentences() { return List.of(); }
  }
  record SectionOfSentences(SentA a) implements Section {
    @Override public String id() { return "x"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }
  record ParagraphOfParagraphs(Para p) implements Paragraph {
    @Override public String id() { return "x"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Sentence> sentences() { return List.of(); }
  }
  record SetOfSentences(Set<SentA> set) implements Paragraph {
    @Override public String id() { return "x"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<Sentence> sentences() { return List.of(); }
  }
  record Sub(Para p) implements Subsection {
    @Override public String id() { return "x"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }
  record TwoLevels(Sub sub, ParagraphHolder holder) implements Part {
    @Override public String id() { return "x"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }
  record ParagraphHolder(Para p) implements Section {
    @Override public String id() { return "x"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }

  private final StructureExporter exporter = new StructureExporter();

  private static Shape.Ref ref(Class<?> type) { return new Shape.Ref(type); }

  // ---------------------------------------------------------------------------------------------------- the tests

  @Test
  void aNodeComponentIsOneChildAndItsWrapperSaysHowMany() {
    Definition.NodeDef sec = (Definition.NodeDef) exporter.export(Sec.class).definition(Sec.class);
    assertEquals(List.of(Role.DATA, Role.CHILD, Role.CHILD, Role.CHILD, Role.CHILD), sec.components().stream().map(Definition.Component::role).toList());
    assertEquals(List.of(Multiplicity.ONE, Multiplicity.ONE, Multiplicity.OPTIONAL, Multiplicity.MANY, Multiplicity.ONE_OR_MORE),
        sec.components().stream().map(Definition.Component::multiplicity).toList());
    assertEquals(new Shape.Sequence(List.of(ref(Para.class), new Shape.Repeat(ref(Para.class), Multiplicity.OPTIONAL), new Shape.Repeat(ref(Para.class), Multiplicity.MANY),
        new Shape.Repeat(ref(Para.class), Multiplicity.ONE_OR_MORE))), sec.content());
    assertEquals(Level.SECTION, sec.level());
  }

  @Test
  void aParagraphHoldsSentencesAndGroupsAndItsIdAndNumberAreData() {
    Definition.NodeDef para = (Definition.NodeDef) exporter.export(Sec.class).definition(Para.class);
    assertEquals(Level.PARAGRAPH, para.level());
    Map<String, Role> roles = new java.util.LinkedHashMap<>();
    for (Definition.Component c : para.components()) roles.put(c.name(), c.role());
    assertEquals(List.of("id", "number", "first", "maybe", "many", "warrants", "pairs"), new ArrayList<>(roles.keySet()));
    assertEquals(Role.DATA, roles.get("id"));
    assertEquals(Role.DATA, roles.get("number"));
    assertEquals(Role.SENTENCE, roles.get("first"));
    assertEquals(Role.SENTENCE, roles.get("maybe"));
    assertEquals(Role.SENTENCE, roles.get("many"));
    assertEquals(Role.GROUP, roles.get("warrants"));
    assertEquals(Role.GROUP, roles.get("pairs"));
  }

  @Test
  void aSealedInterfaceIsAChoiceOfItsPermittedRecordsInTheOrderOfTheirNames() {
    Structure s = exporter.export(Sec.class);
    Definition.ChoiceDef choice = (Definition.ChoiceDef) s.definition(Warrant.class);
    assertEquals(List.of(Argument.class, Existing.class), choice.alternatives());
    assertEquals(Kind.GROUP, s.kindOf(Existing.class));
    assertEquals(Kind.CHOICE, s.kindOf(Warrant.class));
    assertEquals(Kind.SENTENCE, s.kindOf(SentA.class));
    assertEquals(Kind.NODE, s.kindOf(Para.class));
  }

  @Test
  void theSentencesThatAParagraphCanHoldAreFoundThroughGroupsAndChoicesWithTheirMultiplicities() {
    Structure s = exporter.export(Sec.class);
    Definition.NodeDef para = (Definition.NodeDef) s.definition(Para.class);
    Map<Class<?>, Multiplicity> reached = s.reach(para.content(), Kind.SENTENCE);
    Map<Class<?>, Multiplicity> expected = new java.util.LinkedHashMap<>();
    expected.put(SentA.class, Multiplicity.ONE);
    expected.put(SentB.class, Multiplicity.OPTIONAL);
    expected.put(SentC.class, Multiplicity.MANY);
    expected.put(SentE.class, Multiplicity.MANY);   // one of the two warrants, of one or more: zero or more
    expected.put(SentF.class, Multiplicity.MANY);
    expected.put(SentD.class, Multiplicity.MANY);
    expected.put(SentG.class, Multiplicity.ONE_OR_MORE);
    assertEquals(expected, reached);
  }

  @Test
  void aTypeParameterGivesOneVariantOfTheRootForEachPermittedRecordOfItsBound() {
    Structure s = exporter.export(Root.class);
    assertEquals(List.of("siga", "sigb"), s.variants().stream().map(Structure.RootVariant::state).toList());
    assertEquals(new Shape.Sequence(List.of(ref(Sec.class), ref(SigA.class))), s.variants().get(0).content());
    assertEquals(new Shape.Sequence(List.of(ref(Sec.class), ref(SigB.class))), s.variants().get(1).content());
    assertEquals(Kind.CHOICE, s.kindOf(Sig.class));
  }

  @Test
  void anOpenInterfaceThatIsASentenceIsRefusedBecauseItsAlternativesCannotBeListed() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> exporter.export(Wrapper.class));
    assertTrue(e.getMessage().contains("open interface"), e.getMessage());
  }

  record Wrapper(OpenSentence o) implements Section {
    @Override public String id() { return "x"; }
    @Override public Optional<Heading> heading() { return Optional.empty(); }
    @Override public List<io.github.metavacua.rule11.document.Node> children() { return List.of(); }
  }

  @Test
  void aSectionThatHoldsASentenceIsRefused() {
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> exporter.export(SectionOfSentences.class));
    assertTrue(e.getMessage().contains("holds sentences"), e.getMessage());
  }

  @Test
  void aParagraphThatHoldsAParagraphIsRefused() {
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> exporter.export(ParagraphOfParagraphs.class));
    assertTrue(e.getMessage().contains("holds nodes"), e.getMessage());
  }

  @Test
  void onlyOptionalAndListAreReadAsMultiplicities() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> exporter.export(SetOfSentences.class));
    assertTrue(e.getMessage().contains("Optional and List"), e.getMessage());
  }

  @Test
  void aTypeThatStandsAtTwoLevelsIsRefusedBecauseItsHeadingCouldNotBeNamed() {
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> exporter.export(TwoLevels.class));
    assertTrue(e.getMessage().contains("more than one level"), e.getMessage());
  }

  @Test
  void aRootThatIsNotANodeRecordIsRefused() {
    assertThrows(IllegalArgumentException.class, () -> exporter.export(Pair.class));
    assertThrows(IllegalArgumentException.class, () -> exporter.export(String.class));
  }

  @Test
  void theMultiplicitiesCombineAsTheyDoInAGrammar() {
    Map<Multiplicity, Map<Multiplicity, Multiplicity>> expected = new EnumMap<>(Multiplicity.class);
    expected.put(Multiplicity.ONE, Map.of(Multiplicity.ONE, Multiplicity.ONE, Multiplicity.OPTIONAL, Multiplicity.OPTIONAL, Multiplicity.MANY, Multiplicity.MANY,
        Multiplicity.ONE_OR_MORE, Multiplicity.ONE_OR_MORE));
    expected.put(Multiplicity.OPTIONAL, Map.of(Multiplicity.ONE, Multiplicity.OPTIONAL, Multiplicity.OPTIONAL, Multiplicity.OPTIONAL, Multiplicity.MANY, Multiplicity.MANY,
        Multiplicity.ONE_OR_MORE, Multiplicity.MANY));
    expected.put(Multiplicity.MANY, Map.of(Multiplicity.ONE, Multiplicity.MANY, Multiplicity.OPTIONAL, Multiplicity.MANY, Multiplicity.MANY, Multiplicity.MANY,
        Multiplicity.ONE_OR_MORE, Multiplicity.MANY));
    expected.put(Multiplicity.ONE_OR_MORE, Map.of(Multiplicity.ONE, Multiplicity.ONE_OR_MORE, Multiplicity.OPTIONAL, Multiplicity.MANY, Multiplicity.MANY, Multiplicity.MANY,
        Multiplicity.ONE_OR_MORE, Multiplicity.ONE_OR_MORE));
    for (Multiplicity outer : Multiplicity.values()) {
      for (Multiplicity inner : Multiplicity.values()) assertEquals(expected.get(outer).get(inner), outer.then(inner), outer + " of " + inner);
    }
  }

  @Test
  void theGrammarWritesTheMultiplicitiesAsTheElementsOfRelaxNg() throws Exception {
    String grammar = new RelaxNgWriter().write(exporter.export(Sec.class));
    Element root = firstChildNamed(defineOf(grammar, "StructureExporterTest.Sec"), "element");
    assertEquals("article", root.getAttribute("name"), "the root is the article, the document");
    assertEquals(List.of("ref:StructureExporterTest.Para", "optional", "zeroOrMore", "oneOrMore"), patternsOf(root),
        "one Para, an optional one, zero or more, one or more");
    Element paragraph = firstChildNamed(defineOf(grammar, "StructureExporterTest.Para"), "element");
    assertEquals("section", paragraph.getAttribute("name"));
    assertEquals(List.of("optional", "ref:StructureExporterTest.SentA", "optional", "zeroOrMore", "oneOrMore", "oneOrMore"), patternsOf(paragraph),
        "the heading; one SentA; an optional SentB; zero or more SentC; one or more of the choice of warrants; one or more of the pairs");
    assertEquals("heading-h4", firstChildNamed(firstChildNamed(paragraph, "optional"), "ref").getAttribute("name"), "a paragraph in a section has an h4 heading");
  }

  private static List<String> patternsOf(Element element) {
    List<String> patterns = new ArrayList<>();
    NodeList kids = element.getChildNodes();
    for (int i = 0; i < kids.getLength(); i++) {
      if (kids.item(i) instanceof Element e && !e.getLocalName().equals("attribute")) patterns.add(e.getLocalName() + (e.getLocalName().equals("ref") ? ":" + e.getAttribute("name") : ""));
    }
    return patterns;
  }

  @Test
  void theGrammarMakesAChoiceOfTheAlternativesOfASealedInterfaceAndGivesAGroupNoElement() throws Exception {
    String grammar = new RelaxNgWriter().write(exporter.export(Sec.class));
    Element warrant = defineOf(grammar, "StructureExporterTest.Warrant");
    Element choice = firstChildNamed(warrant, "choice");
    List<String> refs = new ArrayList<>();
    for (int i = 0; i < choice.getChildNodes().getLength(); i++) if (choice.getChildNodes().item(i) instanceof Element e) refs.add(e.getAttribute("name"));
    assertEquals(List.of("StructureExporterTest.Argument", "StructureExporterTest.Existing"), refs);
    Element existing = defineOf(grammar, "StructureExporterTest.Existing");
    assertTrue(existing.getElementsByTagNameNS("*", "element").getLength() == 0, "a group has no element of its own");
  }

  @Test
  void theTableHasARowForEachComponentAndTheWordsForItsMultiplicity() {
    String tsv = new StructureTsv().write(exporter.export(Sec.class));
    List<String> lines = tsv.lines().toList();
    assertEquals("type\tkind\tlevel\tposition\tcomponent\tjava_type\trole\tmultiplicity\tprovisions", lines.get(0));
    assertTrue(lines.contains("StructureExporterTest.Sec\tnode\tsection\t3\tmaybe\tOptional<StructureExporterTest.Para>\tchild\toptional\t"), tsv);
    assertTrue(lines.contains("StructureExporterTest.Sec\tnode\tsection\t5\tsome\tList<StructureExporterTest.Para>\tchild\tone-or-more\t"), tsv);
    assertTrue(lines.contains("StructureExporterTest.Para\tnode\tparagraph\t1\tid\tString\tdata\tone\t"), tsv);
    assertTrue(lines.contains("StructureExporterTest.Warrant\tchoice\t\t1\t\tStructureExporterTest.Argument\talternative\talternative\t"), tsv);
    assertTrue(lines.contains("StructureExporterTest.SentD\tplace\tparagraph\t6\twarrants\tStructureExporterTest.Para\tsentence\tmany\t"), tsv);
    assertTrue(tsv.endsWith("\n"));
  }

  // ---------------------------------------------------------------------------------------------------- reading the grammar back

  private static Element defineOf(String grammar, String name) throws Exception {
    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
    f.setNamespaceAware(true);
    f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    org.w3c.dom.Document d = f.newDocumentBuilder().parse(new ByteArrayInputStream(grammar.getBytes(StandardCharsets.UTF_8)));
    NodeList defines = d.getElementsByTagNameNS("http://relaxng.org/ns/structure/1.0", "define");
    for (int i = 0; i < defines.getLength(); i++) if (((Element) defines.item(i)).getAttribute("name").equals(name)) return (Element) defines.item(i);
    throw new AssertionError("the grammar does not define " + name);
  }

  private static Element firstChildNamed(Element parent, String local) {
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element e && local.equals(e.getLocalName())) return e;
    throw new AssertionError(parent.getLocalName() + " has no " + local);
  }
}
