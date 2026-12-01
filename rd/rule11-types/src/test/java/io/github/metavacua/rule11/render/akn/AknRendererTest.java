package io.github.metavacua.rule11.render.akn;

import static io.github.metavacua.rule11.render.akn.AknSupport.AKN;
import static io.github.metavacua.rule11.render.akn.AknSupport.byGuid;
import static io.github.metavacua.rule11.render.akn.AknSupport.children;
import static io.github.metavacua.rule11.render.akn.AknSupport.elements;
import static io.github.metavacua.rule11.render.akn.AknSupport.sentenceTexts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.xml.XMLConstants;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Datum;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Level;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Numeral;
import io.github.metavacua.rule11.document.Origin;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.StatementSentence;
import io.github.metavacua.rule11.document.paper.IdentityParagraph;
import io.github.metavacua.rule11.document.representations.ExistingLawSentence;
import io.github.metavacua.rule11.document.representations.ExistingLawWarrant;
import io.github.metavacua.rule11.document.representations.LegalContentionParagraph;
import io.github.metavacua.rule11.document.representations.LegalContentionsSection;
import io.github.metavacua.rule11.document.representations.RepresentationsPart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.Fixtures;

/** The mapping of each kind of node of the document of a paper to Akoma Ntoso. */
class AknRendererTest {

  private final Rule11Composer composer = new Rule11Composer();
  private final AknRenderer renderer = AknSupport.renderer();

  private io.github.metavacua.rule11.document.paper.Document<? extends io.github.metavacua.rule11.document.signature.SignaturePart> document(Paper<Frcp11> paper) {
    return composer.compose(paper);
  }

  private String akn(Paper<Frcp11> paper) { return renderer.render(document(paper)); }

  private Document dom(Paper<Frcp11> paper) { return AknSupport.parse(akn(paper)); }

  // ------------------------------------------------------------------------------------------------ the document

  @Test
  void theDocumentIsADocInAkomaNtosoWithTheMetadataThePrefaceTheMainBodyAndTheConclusionsInThatOrder() {
    Element root = dom(Fixtures.everyKind()).getDocumentElement();
    assertEquals(AKN, root.getNamespaceURI());
    assertEquals("akomaNtoso", root.getLocalName());
    List<Element> docs = children(root);
    assertEquals(1, docs.size());
    Element doc = docs.get(0);
    assertEquals("doc", doc.getLocalName());
    assertEquals("rule-11-certification", doc.getAttribute("name"));
    assertEquals(List.of("meta", "preface", "mainBody", "conclusions"), children(doc).stream().map(Element::getLocalName).toList());
  }

  @Test
  void theNamespaceIsDeclaredOnTheRootAndOnNoOtherElement() {
    String xml = akn(Fixtures.signed(Fixtures.everyKind()));
    assertEquals(1, xml.split("xmlns", -1).length - 1);
    assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?><akomaNtoso xmlns=\"" + AKN + "\">"), xml.substring(0, 120));
  }

  @Test
  void theFormatIsAknXmlAndTheOutputIsTheSameEveryTime() {
    assertEquals("akn.xml", renderer.extension());
    assertEquals(akn(Fixtures.everyKind()), akn(Fixtures.everyKind()));
  }

  @Test
  void theOutputIsWrittenToAnyAppendable() throws Exception {
    StringBuilder sb = new StringBuilder();
    renderer.render(document(Fixtures.smallest()), sb);
    assertEquals(akn(Fixtures.smallest()), sb.toString());
  }

  // ------------------------------------------------------------------------------------------------ the metadata

  /** Whether two trees are the same: the same names and namespaces, the same attributes, the same text, by the JDK's own comparison of nodes. */
  private static void assertSameTree(Element expected, Element actual, String where) {
    assertTrue(expected.isEqualNode(actual), () -> where + ": the trees differ.\nexpected: " + AknSupport.xml(expected) + "\nactual:   " + AknSupport.xml(actual));
  }

  /** The child elements of the metadata that are carried: all but the identification, which the renderer derives from the paper. */
  private static List<Element> carried(Element meta) {
    return children(meta).stream().filter(e -> !e.getLocalName().equals("identification")).toList();
  }

  /** The block as the renderer writes it: a relative href of a reference (to the matter: {@code README.md}) is relative to the file that holds it, and not to the original's directory. */
  private static Element rebased(Element block) {
    Element copy = (Element) block.cloneNode(true);
    for (Element reference : elements(copy, "TLCReference")) reference.setAttribute("href", AknSupport.TO_MATTER + reference.getAttribute("href"));
    return copy;
  }

  private static void assertCarried(Element expectedMeta, Element actualMeta) {
    List<Element> expected = carried(expectedMeta);
    List<Element> actual = carried(actualMeta);
    assertEquals(expected.stream().map(Element::getLocalName).toList(), actual.stream().map(Element::getLocalName).toList(), "the blocks of the metadata that are carried");
    for (int i = 0; i < expected.size(); i++) assertSameTree(rebased(expected.get(i)), actual.get(i), expected.get(i).getLocalName());
  }

  @Test
  void theMetadataThatBelongsToTheMatterIsCarriedUnchangedAndTheIdentificationIsDerived() {
    Element rendered = AknMeta.parse(akn(Fixtures.everyKind())).element();
    assertCarried(AknMeta.parse(AknSupport.metaXml()).element(), rendered);
    assertEquals(List.of("identification", "classification", "references"), children(rendered).stream().map(Element::getLocalName).toList());
    assertFalse(AknSupport.xml(rendered).contains("fixture-certification"), "the identification of the file that the metadata was read from is not the identification of this document");
  }

  @Test
  void theMetadataOfTheRepositorysOwnCertificationIsCarriedAndItsIdentificationIsNot() throws Exception {
    AknMeta original = AknSupport.originalMeta();
    AknRenderer real = AknSupport.renderer(original);
    Element rendered = AknMeta.parse(real.render(document(Fixtures.signed(Fixtures.everyKind())))).element();
    assertCarried(original.element(), rendered);
    assertTrue(original.eIds().containsAll(Set.of("mclean", "author", "matter", "existing-law", "extension-of-law", "new-law")), original.eIds().toString());
    assertFalse(AknSupport.xml(rendered).contains("mclean-rule-11-certification"), "the Work of the original is not the Work of this document");
  }

  @Test
  void aMetadataBlockWithTextAndMixedContentIsWrittenWithoutAddingWhiteSpaceToIt() {
    String meta = "<meta xmlns=\"" + AKN + "\"><identification source=\"#proponent\"/>"
        + "<notes source=\"#proponent\"><note eId=\"n1\"><p>Some <b>bold</b> text, and <i>some more</i>.</p></note></notes>"
        + "<references source=\"#proponent\"><TLCPerson eId=\"proponent\" href=\"/ontology/person/akn/Fixture\" showAs=\"A. Fixture\"/></references></meta>";
    String xml = new AknRenderer(meta, AknSupport.options()).render(document(Fixtures.smallest()));
    assertTrue(xml.contains("<p>Some <b>bold</b> text, and <i>some more</i>.</p>"), xml);
    assertTrue(xml.contains("<note eId=\"n1\">\n"), xml);
  }

  @Test
  void elementsAndAttributesOfOtherNamespacesAreWrittenInTheirNamespacesAndReadBackAsTheyWere() {
    String meta = "<meta xmlns=\"" + AKN + "\" xmlns:x=\"urn:example:x\"><proprietary source=\"#proponent\" x:flag=\"1\"><x:thing a=\"1\" xml:lang=\"fr\">text</x:thing><bare xmlns=\"\" b=\"2\"/></proprietary></meta>";
    AknRenderer other = new AknRenderer(meta, new AknOptions(AknSupport.links()));
    String xml = other.render(document(Fixtures.smallest()));
    Document dom = AknSupport.parse(xml);
    Element thing = (Element) dom.getElementsByTagNameNS("urn:example:x", "thing").item(0);
    assertEquals("text", thing.getTextContent());
    assertEquals("1", thing.getAttribute("a"));
    assertEquals("fr", thing.getAttributeNS(XMLConstants.XML_NS_URI, "lang"));
    Element bare = (Element) dom.getElementsByTagName("bare").item(0);
    assertEquals(null, bare.getNamespaceURI(), "an element that is in no namespace is written in none: " + xml);
    assertEquals("2", bare.getAttribute("b"));
    assertEquals("1", ((Element) thing.getParentNode()).getAttributeNS("urn:example:x", "flag"), "an attribute of another namespace is written in it: " + xml);
    assertCarried(AknMeta.parse(meta).element(), AknMeta.parse(xml).element());
  }

  @Test
  void aProponentThatTheMetadataDoesNotDescribeIsRefused() {
    String meta = "<meta xmlns=\"" + AKN + "\"><identification source=\"#x\"/></meta>";
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new AknRenderer(meta, AknSupport.options()));
    assertTrue(e.getMessage().contains("#proponent"), e.getMessage());
    new AknRenderer(meta, new AknOptions(AknSupport.links()));
  }

  // ------------------------------------------------------------------------------------------------ the means of derivation

  @Test
  void theMeansOfDerivationOfAnItemOfEvidenceIsABlockNamedSqlAfterTheParagraphsOtherSentencesAsTheOriginalCertificationHasIt() {
    Document dom = dom(Fixtures.everyKind());
    List<Element> blocks = elements(dom, "block");
    assertEquals(List.of("sql", "sql"), blocks.stream().map(b -> b.getAttribute("name")).toList(), "one for the evidence of a fact and one for the evidence of a denial");
    Element fact = byGuid(dom, "FX-F1");
    List<Element> content = children(children(fact, "content").get(0));
    assertEquals(List.of("p", "p", "block"), content.stream().map(Element::getLocalName).toList(), "the contention, the support, the means of derivation");
    assertEquals("Queries:\nSELECT count(*) FROM fixture_table;\nSELECT * FROM fixture_table WHERE fixture = 'a `quoted` word';", content.get(2).getTextContent(),
        "the text exactly as the author wrote it, new lines included");
    Element denial = byGuid(dom, "FX-D1");
    assertEquals("Query: SELECT 1 AS fixture;", children(children(denial, "content").get(0), "block").get(0).getTextContent());
  }

  // ------------------------------------------------------------------------------------------------ the preface

  @Test
  void thePrefaceHoldsTheTitleAndOnePForEachSentenceOfTheIdentity() {
    var d = document(Fixtures.everyKind());
    Document dom = AknSupport.parse(renderer.render(d));
    Element preface = elements(dom, "preface").get(0);
    List<Element> ps = children(preface);
    IdentityParagraph identity = d.identity().paragraph();
    assertEquals(1 + identity.sentences().size(), ps.size());
    assertTrue(ps.stream().allMatch(p -> p.getLocalName().equals("p")));
    Element title = children(ps.get(0), "docTitle").get(0);
    assertEquals(d.identity().title().text(), title.getTextContent());
    assertEquals(d.identity().title().text(), ps.get(0).getTextContent());
    for (int i = 0; i < identity.sentences().size(); i++) {
      assertEquals(identity.sentences().get(i).text(), ps.get(i + 1).getTextContent(), "the sentence " + i + " of the identity");
    }
  }

  @Test
  void theProponentIsADocProponentThatRefersToTheProponentAndTheFullStopAfterItIsText() {
    var d = document(Fixtures.everyKind());
    List<Element> ps = children(elements(AknSupport.parse(renderer.render(d)), "preface").get(0));
    Element proponent = children(ps.get(3), "docProponent").get(0);
    String sentence = d.identity().paragraph().proponent().text();
    assertEquals("A. Fixture, attorney of record (a placeholder).", sentence);
    assertEquals(d.identity().paragraph().proponent().proponent().text(), proponent.getTextContent(), "the element holds the author's text");
    assertEquals(sentence, ps.get(3).getTextContent());
    assertEquals(".", ps.get(3).getLastChild().getTextContent(), "the full stop follows the element, as text of the p");
    assertEquals("#proponent", proponent.getAttribute("refersTo"));
    assertEquals(1, elements(ps.get(3), "docProponent").size());
  }

  @Test
  void theProponentHasNoRefersToWhenTheOptionsNameNoProponent() {
    AknRenderer without = new AknRenderer(AknSupport.metaXml(), new AknOptions(AknSupport.links()));
    Document dom = AknSupport.parse(without.render(document(Fixtures.everyKind())));
    assertFalse(elements(dom, "docProponent").get(0).hasAttribute("refersTo"));
  }

  @Test
  void theDateIsADocDateWhoseDateIsTheTypedDateInIso8601AndTheFullStopAfterItIsText() {
    var d = document(AknPapers.noDenialsStated());
    List<Element> ps = children(elements(AknSupport.parse(renderer.render(d)), "preface").get(0));
    Element date = children(ps.get(4), "docDate").get(0);
    assertEquals("2000-02-29", date.getAttribute("date"));
    assertEquals("29 February 2000", date.getTextContent());
    assertEquals(d.identity().paragraph().date().text(), ps.get(4).getTextContent());
    assertEquals("29 February 2000.", ps.get(4).getTextContent());
    Element early = elements(dom(Fixtures.everyKind()), "docDate").get(0);
    assertEquals("2000-01-01", early.getAttribute("date"));
    assertEquals("1 January 2000", early.getTextContent());
  }

  @Test
  void theCategoryIsADocTypeAndTheCourtIsACourtTypeAndTheLabelAndTheFullStopAroundThemAreText() {
    var d = document(Fixtures.everyKind());
    List<Element> ps = children(elements(AknSupport.parse(renderer.render(d)), "preface").get(0));
    assertEquals("The paper: pleading.", ps.get(1).getTextContent());
    Element type = children(ps.get(1), "docType").get(0);
    assertEquals("pleading", type.getTextContent());
    assertEquals("The paper: ", ps.get(1).getFirstChild().getTextContent(), "the label is text of the p");
    assertEquals("The court: The fixture court (a placeholder).", ps.get(2).getTextContent());
    Element court = children(ps.get(2), "courtType").get(0);
    assertEquals("The fixture court (a placeholder)", court.getTextContent());
    assertEquals("The court: ", ps.get(2).getFirstChild().getTextContent(), "the label is text of the p");
    assertEquals(".", ps.get(2).getLastChild().getTextContent());
    assertEquals(List.of("docTitle"), children(ps.get(0)).stream().map(Element::getLocalName).toList());
    assertEquals(List.of(), children(ps.get(5)), "the matter is text: the vocabulary has no element for it");
  }

  // ------------------------------------------------------------------------------------------------ the nodes

  private record Placed(Node node, Node parent) { }

  /** Every node of the main body: parts, sections, subsections and paragraphs, in document order, with its parent. */
  private static List<Placed> nodes(io.github.metavacua.rule11.document.paper.Document<?> d) {
    List<Placed> out = new ArrayList<>();
    for (Node n : d.children()) if (!n.id().equals("identity")) collect(n, d, out);
    return out;
  }

  private static void collect(Node node, Node parent, List<Placed> out) {
    out.add(new Placed(node, parent));
    for (Node child : node.children()) collect(child, node, out);
  }

  /** The element that a node is written as: in the main body, that of its level; in the conclusions, where the signature is, a block container. */
  private static String elementFor(Node node, boolean inConclusions) {
    if (inConclusions) return "blockContainer";
    return switch (node.level()) {
      case DOCUMENT -> throw new IllegalArgumentException("not a node of the main body");
      case PART -> "part";
      case SECTION -> "section";
      case SUBSECTION -> "subsection";
      case PARAGRAPH -> "paragraph";
    };
  }

  /** The ids of the nodes of the signature, which is subdivision (a): the part and every node in it. */
  private static Set<String> signatureIds(io.github.metavacua.rule11.document.paper.Document<?> d) {
    List<Placed> signature = new ArrayList<>();
    collect(d.signature(), d, signature);
    return signature.stream().map(placed -> placed.node().id()).collect(java.util.stream.Collectors.toSet());
  }

  private static List<Paper<Frcp11>> papers() {
    return List.of(Fixtures.everyKind(), Fixtures.signed(Fixtures.everyKind()), Fixtures.smallest(), Fixtures.signed(Fixtures.smallest()), AknPapers.noDenialsStated(),
        AknPapers.existingLawOnly(), AknPapers.everyMode(), AknPapers.evidenceInTheMatter(), AknPapers.specialCharacters());
  }

  @Test
  void everyNodeOfTheDocumentIsOneElementWhoseGuidIsTheNodesIdAndTheElementsAreNestedAsTheNodesAre() {
    for (Paper<Frcp11> paper : papers()) {
      var d = document(paper);
      Document dom = AknSupport.parse(renderer.render(d));
      Element mainBody = elements(dom, "mainBody").get(0);
      Element conclusions = elements(dom, "conclusions").get(0);
      List<Placed> expected = nodes(d);
      Set<String> signature = signatureIds(d);
      Set<String> guids = new HashSet<>();
      for (Placed placed : expected) {
        boolean closing = signature.contains(placed.node().id());
        Element e = byGuid(dom, placed.node().id());
        assertEquals(elementFor(placed.node(), closing), e.getLocalName(), placed.node().id());
        assertEquals(placed.parent() == d ? (closing ? conclusions : mainBody) : byGuid(dom, placed.parent().id()), e.getParentNode(), "the parent of " + placed.node().id());
        List<String> childIds = children(e).stream().filter(c -> c.hasAttribute("GUID")).map(c -> c.getAttribute("GUID")).toList();
        assertEquals(placed.node().children().stream().map(Node::id).toList(), childIds, "the children of " + placed.node().id());
        guids.add(placed.node().id());
      }
      assertEquals(List.of("b"), children(mainBody).stream().map(e -> e.getAttribute("GUID")).toList(), "subdivision (b) is the only part of the main body");
      assertEquals(List.of("a"), children(conclusions).stream().map(e -> e.getAttribute("GUID")).toList(), "subdivision (a), Signature, is the only part of the conclusions");
      assertEquals(expected.size(), guids.size(), "the ids of the nodes are unique");
    }
  }

  @Test
  void theMainBodyHoldsNothingOfTheIdentity() {
    Document dom = dom(Fixtures.everyKind());
    for (String identityId : List.of("identity", "identity_1")) {
      assertTrue(elements(dom, "mainBody").get(0).getElementsByTagNameNS("*", "*").getLength() > 0);
      assertThrows(IllegalStateException.class, () -> byGuid(dom, identityId), "the identity is the preface, and has no element with its id");
    }
  }

  @Test
  void aHeadingThatBeginsWithANumeralIsANumAndTheRestIsTheHeadingAndThereIsNothingElse() {
    for (Paper<Frcp11> paper : papers()) {
      var d = document(paper);
      Document dom = AknSupport.parse(renderer.render(d));
      for (Placed placed : nodes(d)) {
        Element e = byGuid(dom, placed.node().id());
        List<Element> nums = children(e, "num");
        List<Element> headings = children(e, "heading");
        Optional<Heading> heading = placed.node().heading();
        if (heading.isEmpty()) {
          assertEquals(List.of(), nums, placed.node().id());
          assertEquals(List.of(), headings, placed.node().id());
          continue;
        }
        Optional<Numeral> numeral = heading.get().numeral();
        assertEquals(numeral.isPresent() ? 1 : 0, nums.size(), placed.node().id());
        String num = nums.isEmpty() ? "" : nums.get(0).getTextContent();
        String words = headings.isEmpty() ? "" : headings.get(0).getTextContent();
        numeral.ifPresent(n -> assertEquals(n.text(), num));
        assertEquals(heading.get().text(), numeral.isPresent() && !words.isEmpty() ? num + " " + words : num + words, "the heading of " + placed.node().id());
        assertFalse(words.startsWith(" "), "the space between the numeral and the words is not part of the heading of " + placed.node().id());
        List<String> order = children(e).stream().map(Element::getLocalName).toList();
        assertTrue(order.indexOf("num") <= order.indexOf("heading") || nums.isEmpty() || headings.isEmpty(), order.toString());
      }
    }
  }

  @Test
  void theNumeralAndTheWordsOfTheHeadingsOfTheFixtureAreAsTheRuleHasThem() {
    Document dom = dom(Fixtures.everyKind());
    assertEquals(List.of("(a)", "Signature"), numAndHeading(byGuid(dom, "a")));
    assertEquals(List.of("(b)", "Representations to the Court"), numAndHeading(byGuid(dom, "b")));
    assertEquals(List.of("(b)(1)", "Not being presented for any improper purpose"), numAndHeading(byGuid(dom, "b_1")));
    assertEquals(List.of("(b)(2)", "Claims, defenses, and other legal contentions"), numAndHeading(byGuid(dom, "b_2")));
    assertEquals(List.of("(b)(3)", "Factual contentions"), numAndHeading(byGuid(dom, "b_3")));
    assertEquals(List.of("", "Evidentiary support"), numAndHeading(byGuid(dom, "b_3_supported")));
    assertEquals(List.of("", "Specifically so identified"), numAndHeading(byGuid(dom, "b_3_identified")));
    assertEquals(List.of("(b)(4)", "Denials of factual contentions"), numAndHeading(byGuid(dom, "b_4")));
    assertEquals(List.of("", "Warranted on the evidence"), numAndHeading(byGuid(dom, "b_4_warranted")));
    assertEquals(List.of("1.", "The fixture claim is warranted."), numAndHeading(byGuid(dom, "FX-L1")));
    assertEquals(List.of("2.", ""), numAndHeading(byGuid(dom, "FX-L2")));
    assertEquals(List.of("1.", ""), numAndHeading(byGuid(dom, "FX-F1")));
    assertEquals(List.of("", ""), numAndHeading(byGuid(dom, "b_1_1")));
  }

  private static List<String> numAndHeading(Element e) {
    List<Element> num = children(e, "num");
    List<Element> heading = children(e, "heading");
    return List.of(num.isEmpty() ? "" : num.get(0).getTextContent(), heading.isEmpty() ? "" : heading.get(0).getTextContent());
  }

  @Test
  void aParagraphsContentHoldsOnePForEachSentenceWithExactlyTheTextOfTheSentenceAndOtherNodesHoldNoContent() {
    for (Paper<Frcp11> paper : papers()) {
      var d = document(paper);
      Document dom = AknSupport.parse(renderer.render(d));
      for (Placed placed : nodes(d)) {
        Element e = byGuid(dom, placed.node().id());
        if (placed.node().level() == Level.PARAGRAPH) {
          assertEquals(placed.node().sentences().stream().map(Sentence::text).toList(), sentenceTexts(e), "the sentences of " + placed.node().id());
          assertEquals(e.getLocalName().equals("paragraph") ? 1 : 0, children(e, "content").size(), "a paragraph of the main body has a content, and a block container of the conclusions has its sentences itself");
        } else {
          assertEquals(List.of(), children(e, "content"), placed.node().id());
        }
      }
    }
  }

  @Test
  void noWhiteSpaceIsAddedInsideTheElementsThatHoldText() {
    for (Paper<Frcp11> paper : papers()) {
      String xml = akn(paper);
      assertFalse(xml.matches("(?s).*<(p|heading|num|docTitle|docProponent|docDate|ref)\\b[^>]*>\\s.*"), "white space after the start of an element that holds text");
      assertFalse(xml.matches("(?s).*\\s</(p|heading|num|docTitle|docProponent|docDate|ref)>.*"), "white space before the end of an element that holds text");
      Document dom = AknSupport.parse(xml);
      for (String local : List.of("p", "heading", "num", "docTitle", "docProponent", "docDate", "ref")) {
        for (Element e : elements(dom, local)) {
          if (e.getParentNode().getNodeName().equals("meta")) continue;
          assertFalse(e.getTextContent().contains("\n") || e.getTextContent().contains("\t"), local + ": " + e.getTextContent());
          for (var n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
            assertFalse(n.getNodeType() == org.w3c.dom.Node.TEXT_NODE && n.getTextContent().isBlank(), "a text node of only white space in a " + local);
          }
        }
      }
    }
  }

  // ------------------------------------------------------------------------------------------------ the kinds of paragraph

  private static String attr(Document dom, String eId, String name) { return byGuid(dom, eId).hasAttribute(name) ? byGuid(dom, eId).getAttribute(name) : null; }

  @Test
  void theParagraphsWhoseIdIsNotFixedByTheirKindNameTheirKindAndTheOthersHaveNoClass() {
    Document unsigned = dom(Fixtures.everyKind());
    assertEquals("legal-contention", attr(unsigned, "FX-L1", "class"));
    assertEquals("legal-contention", attr(unsigned, "FX-L2", "class"));
    assertEquals("factual-contention", attr(unsigned, "FX-F1", "class"));
    assertEquals("likely-evidentiary-support", attr(unsigned, "FX-F2", "class"));
    assertEquals("likely-evidentiary-support", attr(unsigned, "FX-F3", "class"));
    assertEquals("warranted-denial", attr(unsigned, "FX-D1", "class"));
    assertEquals("belief-denial", attr(unsigned, "FX-D2", "class"));
    for (String fixed : List.of("a_unsigned", "a_verification", "b_1_1")) assertEquals(null, attr(unsigned, fixed, "class"), fixed);
    Document signed = dom(Fixtures.signed(Fixtures.everyKind()));
    assertEquals("signer", attr(signed, "a_signer_1", "class"));
    assertEquals("signer", attr(signed, "a_signer_2", "class"));
    assertEquals(null, attr(signed, "a_signed", "class"));
    assertEquals(null, attr(dom(AknPapers.noDenialsStated()), "b_4_none", "class"));
  }

  @Test
  void onlyTheLegalContentionsAndTheProponentHaveARefersTo() {
    for (Paper<Frcp11> paper : papers()) {
      Document dom = AknSupport.parse(akn(paper));
      var all = dom.getElementsByTagNameNS(AKN, "*");
      for (int i = 0; i < all.getLength(); i++) {
        Element e = (Element) all.item(i);
        if (e.hasAttribute("refersTo") && !e.getLocalName().equals("docProponent")) {
          assertEquals("paragraph", e.getLocalName());
          assertEquals("legal-contention", e.getAttribute("class"));
        }
        if (e.getLocalName().equals("paragraph") && "legal-contention".equals(e.getAttribute("class"))) assertTrue(e.hasAttribute("refersTo"), e.getAttribute("GUID"));
      }
    }
  }

  @Test
  void aLegalContentionRefersToTheKindOfWarrantItRestsOn() {
    Document modes = dom(AknPapers.everyMode());
    assertEquals("#extension-of-law", attr(modes, "FX-M1", "refersTo"), "an argument for extending");
    assertEquals("#extension-of-law", attr(modes, "FX-M2", "refersTo"), "an argument for modifying");
    assertEquals("#extension-of-law", attr(modes, "FX-M3", "refersTo"), "an argument for reversing");
    assertEquals("#new-law", attr(modes, "FX-M4", "refersTo"), "an argument for establishing new law");
    assertEquals("#new-law", attr(modes, "FX-M5", "refersTo"), "an argument for extending and one for new law");
    assertEquals("#extension-of-law", attr(modes, "FX-M6", "refersTo"), "existing law and an argument for modifying");
    assertEquals("#existing-law", attr(dom(AknPapers.existingLawOnly()), "FX-E1", "refersTo"), "existing law alone");
    Document fixture = dom(Fixtures.everyKind());
    assertEquals("#extension-of-law", attr(fixture, "FX-L1", "refersTo"));
    assertEquals("#new-law", attr(fixture, "FX-L2", "refersTo"));
  }

  @Test
  void aLegalContentionStatesItsContentionAndThenItsWarrantsInOrder() {
    Document dom = dom(Fixtures.everyKind());
    assertEquals(List.of("The fixture claim is a claim that exists only to be typed.",
        "Warranted by: existing law (Fixture Code section 1 (a placeholder)).",
        "Warranted by: a nonfrivolous argument for extending the fixture statute to the fixture facts.",
        "Existing law: Fixture v. Fixture, 1 F. Supp. 1 (a placeholder)."), sentenceTexts(byGuid(dom, "FX-L1")));
  }

  // ------------------------------------------------------------------------------------------------ links

  private static List<String> hrefs(Element scope) { return elements(scope, "ref").stream().map(r -> r.getAttribute("href")).toList(); }

  @Test
  void aDatumThatLinksIsARefWithTheLinkAsHrefAndTheDatumsTextAndOtherSpansAreText() {
    Document dom = dom(Fixtures.everyKind());
    Element support = AknSupport.children(AknSupport.children(byGuid(dom, "FX-F1"), "content").get(0), "p").get(1);
    assertEquals(List.of("https://example.invalid/page", "https://example.invalid/excerpts"), hrefs(support));
    String page = "the fixture web page (https://example.invalid/page, read on 2000-01-02)";
    String excerpts = "the fixture excerpts (https://example.invalid/excerpts, SHA-256 " + "f".repeat(64) + ")";
    assertEquals(List.of(page, excerpts), elements(support, "ref").stream().map(Element::getTextContent).toList());
    assertEquals("Evidentiary support: " + page + "; " + excerpts + ".", support.getTextContent());
    assertEquals(List.of(), hrefs(byGuid(dom, "FX-L2")), "a datum without a link is text");
    assertEquals(List.of("https://example.invalid/fixture-v-fixture"), hrefs(byGuid(dom, "FX-L1")));
    assertEquals(List.of(AknSupport.TO_MATTER + "evidence/fixture.md"), hrefs(byGuid(dom, "FX-F2")));
    assertEquals(List.of("https://example.invalid/page"), hrefs(byGuid(dom, "FX-D1")));
    assertEquals(List.of(), hrefs(byGuid(dom, "b_1_1")));
  }

  @Test
  void theLinkPolicyDecidesTheHrefOfARefAndOfTheCarriedMetadata() {
    AknRenderer prefixed = new AknRenderer(AknSupport.metaXml(), new AknOptions(link -> URI.create("urn:link:" + link)));
    Document dom = AknSupport.parse(prefixed.render(document(Fixtures.everyKind())));
    assertEquals(List.of("urn:link:https://example.invalid/page", "urn:link:https://example.invalid/excerpts"), hrefs(byGuid(dom, "FX-F1")));
    assertEquals(List.of("urn:link:" + AknSupport.MATTER_DIRECTORY + "evidence/fixture.md"), hrefs(byGuid(dom, "FX-F2")));
    assertEquals("urn:link:README.md", elements(dom, "TLCReference").get(0).getAttribute("href"), "an href of the carried metadata is a link too: the policy is asked, and decides");
    assertEquals("urn:link:/ontology/person/akn/Fixture", elements(dom, "TLCPerson").get(0).getAttribute("href"));
  }

  @Test
  void aLinkPolicyThatGivesNoHrefIsRefused() {
    AknRenderer blank = new AknRenderer(AknSupport.metaXml(), new AknOptions(link -> URI.create("")));
    assertThrows(IllegalArgumentException.class, () -> blank.render(document(Fixtures.everyKind())));
  }

  @Test
  void theLinksOfTheDataAreRelativeToTheFileAndAUriIsKept() {
    Document dom = dom(AknPapers.evidenceInTheMatter());
    String file = AknSupport.TO_MATTER + "evidence/fixture-findings.md";
    assertEquals(List.of(file, "ni:///sha-256;f4OxZX_x_FO5LcGBSKHWXfwtSx-j1ncoSt3SABJtkGk", file + "#findings-1"), hrefs(byGuid(dom, "FX-V1")));
  }

  @Test
  void theLinksOfTheDataAndTheReferencesOfTheMetadataHaveTheirOwnPolicies() {
    AknRenderer two = new AknRenderer(AknSupport.metaXml(), new AknOptions(Optional.empty(), link -> URI.create("data:" + link), link -> URI.create("metadata:" + link)));
    Document dom = AknSupport.parse(two.render(document(Fixtures.everyKind())));
    assertEquals(List.of("data:https://example.invalid/page", "data:https://example.invalid/excerpts"), hrefs(byGuid(dom, "FX-F1")));
    assertEquals("metadata:README.md", elements(dom, "TLCReference").get(0).getAttribute("href"));
    assertEquals("metadata:/ontology/person/akn/Fixture", elements(dom, "TLCPerson").get(0).getAttribute("href"));
  }

  @Test
  void theCharactersThatXmlEscapesSurviveInTextAndInAttributes() {
    var d = document(AknPapers.specialCharacters());
    Document dom = AknSupport.parse(renderer.render(d));
    Element paragraph = byGuid(dom, "FX-V2");
    assertEquals(d.representations().factual().supported().orElseThrow().paragraphs().getFirst().sentences().stream().map(Sentence::text).toList(), sentenceTexts(paragraph));
    assertTrue(sentenceTexts(paragraph).get(0).contains("<angle brackets> & \"double quotes\" and 'single quotes'"));
    assertTrue(sentenceTexts(paragraph).get(0).contains("😀"));
    assertEquals(List.of("https://example.invalid/search?a=1&b='2'&c=3"), hrefs(paragraph), "an ampersand and an apostrophe, which a URI may have, are written as XML escapes them and read back");
    assertTrue(AknXsd.errors(renderer.render(d)).isEmpty());
  }

  @Test
  void aCarriageReturnALineFeedAndATabInASentenceAreReadBackUnchanged() {
    String purpose = "line one\r\nline two\tend\rlast\n";
    String xml = akn(Fixtures.withPurpose(purpose));
    assertTrue(xml.contains("line one&#13;\nline two"), "the carriage return is a character reference, for a parser would read a raw one as a line feed: " + xml);
    assertEquals(List.of(purpose), sentenceTexts(byGuid(AknSupport.parse(xml), "b_1_1")));
    // an href cannot hold them: a link is a URI (Fixtures.withEvidenceAt refuses one that has them); that the writer keeps them exactly in an attribute value is tested by DomWriterTest
  }

  @Test
  void everyElementThatTheRendererWritesIsOneOfAClosedSetInTheAkomaNtosoNamespace() {
    Set<String> names = Set.of("akomaNtoso", "doc", "preface", "mainBody", "conclusions", "part", "section", "subsection", "paragraph", "blockContainer", "num", "heading", "content", "p",
        "docTitle", "docType", "courtType", "docProponent", "docDate", "docStatus", "signature", "date", "ref", "block");
    for (Paper<Frcp11> paper : papers()) {
      Document dom = dom(paper);
      var all = dom.getElementsByTagNameNS("*", "*");
      for (int i = 0; i < all.getLength(); i++) {
        Element e = (Element) all.item(i);
        boolean inMeta = false;
        for (org.w3c.dom.Node n = e; n != null && !inMeta; n = n.getParentNode()) inMeta = n instanceof Element a && a.getLocalName().equals("meta");
        if (inMeta) continue;
        assertEquals(AKN, e.getNamespaceURI(), e.getLocalName());
        assertTrue(names.contains(e.getLocalName()) || e.getLocalName().equals("meta"), e.getLocalName());
      }
    }
  }

  @Test
  void theBlocksAreOnLinesOfTheirOwnIndentedByTwoSpacesAndNothingThatHoldsTextIsBroken() {
    String xml = akn(Fixtures.signed(Fixtures.everyKind()));
    List<String> lines = xml.lines().toList();
    assertTrue(lines.get(0).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?><akomaNtoso xmlns=\""), lines.get(0));
    assertEquals("  <doc name=\"rule-11-certification\">", lines.get(1));
    assertEquals("    <meta>", lines.get(2));
    assertEquals("      <identification source=\"#proponent\">", lines.get(3));
    assertEquals("</akomaNtoso>", lines.get(lines.size() - 1));
    for (String block : List.of("preface", "mainBody", "conclusions", "part", "section", "subsection", "paragraph", "blockContainer", "content")) {
      long starts = lines.stream().filter(l -> l.stripLeading().startsWith("<" + block + " ") || l.stripLeading().equals("<" + block + ">")).count();
      long ends = lines.stream().filter(l -> l.stripLeading().equals("</" + block + ">")).count();
      assertTrue(starts > 0, "the signed fixture has a " + block);
      assertEquals(starts, ends, "every " + block + " starts on a line of its own and ends on one");
    }
    for (String line : lines) {
      String tag = line.stripLeading();
      if (tag.startsWith("<p>") || tag.startsWith("<num>") || tag.startsWith("<heading>")) assertTrue(tag.matches("<(p|num|heading)>.*</(p|num|heading)>"), "a sentence, a number and a heading are on one line: " + line);
    }
  }

  // ------------------------------------------------------------------------------------------------ the state of the paper

  @Test
  void anUnsignedPaperHasTheUnsignedParagraphAndASignedPaperHasItsSignersAndTheSignedParagraph() {
    Document unsigned = dom(Fixtures.everyKind());
    Element a = byGuid(unsigned, "a");
    assertEquals("conclusions", a.getParentNode().getLocalName(), "the signature is in the conclusions");
    assertEquals(List.of("a_unsigned", "a_verification"), children(a, "blockContainer").stream().map(p -> p.getAttribute("GUID")).toList());
    assertEquals(List.of("Unsigned.", "Address, e-mail address, and telephone number: —"), sentenceTexts(byGuid(unsigned, "a_unsigned")));
    Document signed = dom(Fixtures.signed(Fixtures.everyKind()));
    assertEquals(List.of("a_signer_1", "a_signer_2", "a_signed", "a_verification"), children(byGuid(signed, "a"), "blockContainer").stream().map(p -> p.getAttribute("GUID")).toList());
    assertEquals("A. Fixture (a placeholder), attorney of record.", sentenceTexts(byGuid(signed, "a_signer_1")).get(0));
    assertEquals("B. Fixture (a placeholder), unrepresented party.", sentenceTexts(byGuid(signed, "a_signer_2")).get(0));
    assertTrue(sentenceTexts(byGuid(signed, "a_signed")).get(0).startsWith("Signed: 3 January 2000 (sha256:"));
  }

  @Test
  void theStateOfThePaperIsADocStatusAndAnUnsignedPaperHasNoSignature() {
    Document unsigned = dom(Fixtures.everyKind());
    assertEquals(List.of("Unsigned"), elements(unsigned, "docStatus").stream().map(Element::getTextContent).toList());
    Element status = elements(byGuid(unsigned, "a_unsigned"), "docStatus").get(0);
    assertEquals("Unsigned.", status.getParentNode().getTextContent(), "the full stop is text of the p");
    assertEquals(List.of(), elements(unsigned, "signature"));
    assertEquals(List.of(), elements(unsigned, "date"), "the signature date is the typed date of a paper that is signed");
  }

  @Test
  void aSignedPaperSaysSoInADocStatusAndEachSignerIsASignatureThatHoldsTheSignerAndTheCapacityAndNotTheFullStop() {
    Document signed = dom(Fixtures.signed(Fixtures.everyKind()));
    assertEquals(List.of("Signed"), elements(signed, "docStatus").stream().map(Element::getTextContent).toList());
    assertEquals("Signed", elements(byGuid(signed, "a_signed"), "docStatus").get(0).getTextContent());
    assertTrue(sentenceTexts(byGuid(signed, "a_signed")).get(0).startsWith("Signed: "), "the colon and the rest are text of the p");
    for (String signer : List.of("a_signer_1", "a_signer_2")) {
      Element paragraph = byGuid(signed, signer);
      assertEquals("signer", paragraph.getAttribute("class"));
      List<Element> signatures = elements(paragraph, "signature");
      assertEquals(1, signatures.size(), signer);
      assertEquals(sentenceTexts(paragraph).get(0), signatures.get(0).getTextContent() + ".", signer);
    }
    assertEquals("A. Fixture (a placeholder), attorney of record", elements(byGuid(signed, "a_signer_1"), "signature").get(0).getTextContent());
    assertEquals("B. Fixture (a placeholder), unrepresented party", elements(byGuid(signed, "a_signer_2"), "signature").get(0).getTextContent());
    assertEquals(2, elements(signed, "signature").size());
    List<Element> dates = elements(signed, "date");
    assertEquals(1, dates.size());
    assertEquals("2000-01-03", dates.get(0).getAttribute("date"));
    assertEquals("3 January 2000", dates.get(0).getTextContent());
    assertEquals("a_signed", dates.get(0).getParentNode().getParentNode().getAttributes().getNamedItem("GUID").getNodeValue());
  }

  @Test
  void aPaperWithNothingUnderItsContentionsHasSectionsWithNothingInThem() {
    Document dom = dom(Fixtures.smallest());
    for (String id : List.of("b_2", "b_3", "b_4")) {
      Element section = byGuid(dom, id);
      assertEquals(List.of(), children(section).stream().filter(c -> !List.of("num", "heading").contains(c.getLocalName())).toList(), id);
    }
    assertEquals(List.of("b"), children(elements(dom, "mainBody").get(0)).stream().map(e -> e.getAttribute("GUID")).toList());
    assertEquals(List.of("a"), children(elements(dom, "conclusions").get(0)).stream().map(e -> e.getAttribute("GUID")).toList());
  }

  @Test
  void aPaperThatSaysItDeniesNothingHasThatStatementAsTheOnlyParagraphOfB4() {
    Document dom = dom(AknPapers.noDenialsStated());
    assertEquals(List.of("b_4_none"), children(byGuid(dom, "b_4"), "paragraph").stream().map(p -> p.getAttribute("GUID")).toList());
    assertEquals(List.of("No pleading to which this fixture responds has been served."), sentenceTexts(byGuid(dom, "b_4_none")));
  }

  // ------------------------------------------------------------------------------------------------ identifiers

  private io.github.metavacua.rule11.document.paper.Document<UnsignedPart> withLegalContentions(List<LegalContentionParagraph> paragraphs) {
    var d = composer.compose(AknPapers.noDenialsStated());
    RepresentationsPart r = d.representations();
    return new io.github.metavacua.rule11.document.paper.Document<>(d.id(), d.identity(), d.signature(),
        new RepresentationsPart(r.leadIn(), r.purpose(), new LegalContentionsSection(paragraphs), r.factual(), r.denials()));
  }

  private static LegalContentionParagraph contention(String id) { return contention(id, 1); }

  private static LegalContentionParagraph contention(String id, int number) {
    Origin origin = new Origin("o", "p");
    return new LegalContentionParagraph(id, number, Optional.empty(), new StatementSentence(new Content(Statement.of("A contention."), origin)),
        List.of(new ExistingLawWarrant(new ExistingLawSentence(List.of(Datum.of("a citation", origin))))));
  }

  @Test
  void aNodeWhoseIdIsTheIdOfAnotherNodeIsRefused() {
    for (String clash : List.of("b_2", "a", "identity", "identity_1", "b_1_1")) {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> renderer.render(withLegalContentions(List.of(contention(clash)))), clash);
      assertTrue(e.getMessage().contains("'" + clash + "'"), e.getMessage());
    }
    IllegalArgumentException twice = assertThrows(IllegalArgumentException.class, () -> renderer.render(withLegalContentions(List.of(contention("X1"), contention("X1")))));
    assertTrue(twice.getMessage().contains("'X1'"), twice.getMessage());
  }

  @Test
  void aNodeWhoseIdIsAnEIdOfTheMetadataIsNotARefusalBecauseTheIdIsAGuidAndTheEIdIsMadeFromThePlace() {
    for (String id : List.of("proponent", "author", "matter", "new-law")) {
      String xml = renderer.render(withLegalContentions(List.of(contention(id))));
      Document dom = AknSupport.parse(xml);
      assertEquals("part_b__sec_2__para_1", byGuid(dom, id).getAttribute("eId"), "the node whose id is " + id);
      assertEquals("paragraph", byGuid(dom, id).getLocalName());
      assertEquals(List.of(), AknXsd.errors(xml), "the metadata has an element with the eId " + id + ", and the document is valid all the same");
    }
    assertNotNull(renderer.render(withLegalContentions(List.of(contention("X1", 1), contention("X2", 2)))));
  }

  @Test
  void anEIdOfTheMetadataThatTheStructureOfTheDocumentWouldGiveAnotherElementIsRefused() {
    String meta = "<meta xmlns=\"" + AKN + "\"><references source=\"#part_b\"><TLCPerson eId=\"part_b\" href=\"/ontology/person/akn/Fixture\" showAs=\"A. Fixture\"/></references></meta>";
    AknRenderer clashing = new AknRenderer(meta, new AknOptions(link -> link).withProponent(new MetaReference("part_b")));
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> clashing.render(document(Fixtures.smallest())));
    assertTrue(e.getMessage().contains("'part_b'") && e.getMessage().contains("unique"), e.getMessage());
  }
}
