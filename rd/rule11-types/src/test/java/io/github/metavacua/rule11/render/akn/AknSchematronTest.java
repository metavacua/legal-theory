package io.github.metavacua.rule11.render.akn;

import static io.github.metavacua.rule11.render.akn.DomEdit.append;
import static io.github.metavacua.rule11.render.akn.DomEdit.element;
import static io.github.metavacua.rule11.render.akn.DomEdit.remove;
import static io.github.metavacua.rule11.render.akn.DomEdit.replaceInText;
import static io.github.metavacua.rule11.render.akn.DomEdit.sentence;
import static io.github.metavacua.rule11.render.akn.DomEdit.sentences;
import static io.github.metavacua.rule11.render.akn.DomEdit.setText;
import static io.github.metavacua.rule11.render.akn.DomEdit.unwrap;
import static io.github.metavacua.rule11.render.akn.DomEdit.unwrapRefs;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.ls.DOMImplementationLS;
import org.w3c.dom.ls.LSOutput;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The Schematron rules of {@code spec/rule11-akn.sch}, which say what the Akoma Ntoso schema cannot. A document that is right passes every rule. For each rule
 * there is a document that is made wrong in one way, as an edit of the DOM of a right one, and the test says which rules it breaks, exactly; and whether the
 * schema would have accepted it, which for most of the edits it would: those are the defects that only these rules find. The rules are run by lxml (see
 * {@link AknSchematron}: the JDK has no Schematron), so these tests are skipped where {@code python3} with lxml is not.
 */
class AknSchematronTest {

  private static final String SCH = "http://purl.oclc.org/dsdl/schematron";

  private final AknSchematron schematron = new AknSchematron();
  private final Rule11Composer composer = new Rule11Composer();
  private final AknRenderer renderer = AknSupport.renderer();

  private Document akn(Paper<Frcp11> paper) { return AknSupport.parse(renderer.render(composer.compose(paper))); }

  private static void needPython() { assumeTrue(Python.hasLxml(), "python3 with lxml is not available here, so the rules of spec/rule11-akn.sch are not run"); }

  // ------------------------------------------------------------------------------------------------ the documents that are right

  @Test
  void theUnsignedFixturePassesEveryRule() {
    needPython();
    assertEquals(List.of(), schematron.failures(akn(Fixtures.everyKind())));
  }

  @Test
  void theSignedFixturePassesEveryRule() {
    needPython();
    assertEquals(List.of(), schematron.failures(akn(Fixtures.signed(Fixtures.everyKind()))));
  }

  @Test
  void theSmallestPaperPassesEveryRuleUnsignedAndSigned() {
    needPython();
    assertEquals(List.of(), schematron.failures(akn(Fixtures.smallest())));
    assertEquals(List.of(), schematron.failures(akn(Fixtures.signed(Fixtures.smallest()))));
  }

  @Test
  void thePapersThatFillTheOtherAlternativesPassEveryRule() {
    needPython();
    assertEquals(List.of(), schematron.failures(akn(AknPapers.noDenialsStated())));
    assertEquals(List.of(), schematron.failures(akn(AknPapers.existingLawOnly())));
    assertEquals(List.of(), schematron.failures(akn(AknPapers.everyMode())));
  }

  @Test
  void theDocumentPassesEveryRuleWithTheMetadataOfTheRepositorysOwnCertification() throws IOException {
    needPython();
    AknRenderer real = AknSupport.renderer(AknSupport.originalMeta());
    assertEquals(List.of(), schematron.failures(AknSupport.parse(real.render(composer.compose(Fixtures.signed(Fixtures.everyKind()))))));
  }

  // ------------------------------------------------------------------------------------------------ the documents that are made wrong

  /**
   * A defect: a name, whether it is seeded into the signed fixture or the unsigned one, the edit, the asserts that must fail, and whether the Akoma Ntoso
   * schema still accepts the document (so the defect is one that the schema cannot find).
   */
  private record Defect(String name, boolean signed, boolean schemaAccepts, Consumer<Document> edit, Set<String> failures) {
    @Override public String toString() { return name; }
  }

  private static Defect defect(String name, boolean signed, boolean schemaAccepts, Consumer<Document> edit, String... failures) {
    return new Defect(name, signed, schemaAccepts, edit, Set.of(failures));
  }

  private static void moveTo(Document d, String paragraph, String newParent) { element(d, newParent).appendChild(element(d, paragraph)); }

  static Stream<Defect> defects() {
    return Stream.of(
        // identifiers
        defect("two elements have the same eId", false, false,
            d -> element(d, "FX-F3").setAttribute("eId", "FX-F2"), "eid-unique"),
        // the document and the preface
        defect("the main body has a part that is neither (a) nor (b)", false, true,
            d -> append(AknSupport.elements(d, "mainBody").get(0), "part").setAttribute("eId", "c"), "main-body-parts"),
        defect("the preface does not say when the paper is presented", false, true,
            d -> unwrap(AknSupport.elements(d, "docDate").get(0)), "preface-identity"),
        // (a) Signature
        defect("the signature part says neither that the paper is unsigned nor that it is signed", false, true,
            d -> setText(sentence(d, "a_unsigned", "Unsigned."), "Draft."), "signature-states-state"),
        defect("a signed paper also says that it is unsigned", true, true,
            d -> append(AknSupport.children(element(d, "a_signed"), "content").get(0), "p").setTextContent("Unsigned."), "signature-not-both", "unsigned-has-no-signer"),
        defect("a signed paper has no signer", true, true,
            d -> { remove(element(d, "a_signer_1")); remove(element(d, "a_signer_2")); }, "signed-has-signer"),
        defect("an unsigned paper has a signer", false, true,
            d -> element(d, "a_unsigned").setAttribute("class", "signer"), "unsigned-has-no-signer"),
        defect("a signer paragraph is not in the signature part", false, true,
            d -> element(d, "b_1_1").setAttribute("class", "signer"), "signer-in-signature", "signer-states-contact"),
        defect("a signer does not state the contact details", true, true,
            d -> replaceInText(sentence(d, "a_signer_1", "Address, e-mail address, and telephone number:"), "Address, e-mail address, and telephone number:", "Reachable at:"),
            "signer-states-contact"),
        // (b) Representations to the Court
        defect("subdivision (b) lacks (b)(3)", false, true,
            d -> remove(element(d, "b_3")), "representations-sections"),
        defect("a paragraph of (b)(2) is not a legal contention", false, true,
            d -> element(d, "FX-L2").removeAttribute("class"), "legal-section-holds-legal-contentions"),
        defect("a paragraph of the supported factual contentions is not a factual contention", false, true,
            d -> element(d, "FX-F1").removeAttribute("class"), "supported-subsection-holds-factual-contentions"),
        defect("a paragraph of the identified factual contentions is not one that will likely have support", false, true,
            d -> element(d, "FX-F2").removeAttribute("class"), "identified-subsection-holds-anticipated-contentions"),
        defect("a paragraph of the warranted denials is not a warranted denial", false, true,
            d -> element(d, "FX-D1").removeAttribute("class"), "warranted-subsection-holds-warranted-denials"),
        defect("a paragraph of the identified denials is not a denial on belief", false, true,
            d -> element(d, "FX-D2").removeAttribute("class"), "identified-denials-subsection-holds-belief-denials"),
        // (b)(2)
        defect("a legal contention is not warranted", false, true,
            d -> setText(sentence(d, "FX-L2", "Warranted by"), "Because the fixture says so."), "legal-contention-warranted-by"),
        defect("a legal contention does not say what kind of warrant it relies on", false, true,
            d -> element(d, "FX-L1").removeAttribute("refersTo"), "legal-contention-refers-to-warrant"),
        defect("a legal contention is not in (b)(2)", false, true,
            d -> moveTo(d, "FX-L1", "b_3"), "legal-contention-in-legal-section"),
        // (b)(3)
        defect("a factual contention has no ref to its evidence", false, true,
            d -> unwrapRefs(element(d, "FX-F1")), "factual-contention-ref"),
        defect("a factual contention does not state its evidentiary support", false, true,
            d -> replaceInText(sentence(d, "FX-F1", "Evidentiary support"), "Evidentiary support", "Sources"), "factual-contention-support"),
        defect("a factual contention with support is among those that are identified", false, true,
            d -> moveTo(d, "FX-F1", "b_3_identified"), "factual-contention-in-supported-subsection", "identified-subsection-holds-anticipated-contentions"),
        defect("a factual contention that will likely have support is among those that have it", false, true,
            d -> moveTo(d, "FX-F3", "b_3_supported"), "anticipated-contention-in-identified-subsection", "supported-subsection-holds-factual-contentions"),
        // (b)(4)
        defect("a denial warranted on the evidence has no ref to the evidence", false, true,
            d -> unwrapRefs(element(d, "FX-D1")), "warranted-denial-ref"),
        defect("a denial warranted on the evidence is among those on belief", false, true,
            d -> moveTo(d, "FX-D1", "b_4_identified"), "warranted-denial-in-warranted-subsection", "identified-denials-subsection-holds-belief-denials"),
        defect("a denial on belief is among those warranted on the evidence", false, true,
            d -> moveTo(d, "FX-D2", "b_4_warranted"), "belief-denial-in-identified-subsection", "warranted-subsection-holds-warranted-denials"),
        // references to the metadata, and links
        defect("the proponent refers to an element that the metadata does not have", false, true,
            d -> AknSupport.elements(d, "docProponent").get(0).setAttribute("refersTo", "#nobody"), "refers-to-resolves"),
        defect("a ref has no target", false, true,
            d -> AknSupport.elements(d, "ref").get(0).setAttribute("href", ""), "ref-has-target"),
        defect("a ref says nothing", false, true,
            d -> setText(AknSupport.elements(d, "ref").get(0), ""), "ref-has-text"),
        // what the schema allows empty, and white space
        defect("a paragraph states nothing", false, true,
            d -> sentences(d, "FX-F3").forEach(DomEdit::remove), "paragraph-has-sentences"),
        defect("a sentence is empty", false, true,
            d -> setText(sentence(d, "b_1_1", "This paper"), ""), "text-not-empty", "text-not-padded"),
        defect("white space is added to the start of a sentence", false, true,
            d -> setText(sentence(d, "b_1_1", "This paper"), " This paper is a test fixture."), "text-not-padded"),
        defect("white space is added to the end of a heading", false, true,
            d -> setText(AknSupport.children(element(d, "b_2"), "heading").get(0), "Claims, defenses, and other legal contentions\n  "), "text-not-padded"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("defects")
  void aDefectIsRejectedByTheRuleThatStatesIt(Defect defect) throws IOException {
    needPython();
    Document d = akn(defect.signed ? Fixtures.signed(Fixtures.everyKind()) : Fixtures.everyKind());
    defect.edit.accept(d);
    Path file = writeForReading(defect, d);
    assertEquals(defect.failures, new TreeSet<>(schematron.failures(file)), "the asserts that fail (the document is right before the edit: see the tests above)");
    assertEquals(defect.schemaAccepts, AknXsd.errors(d).isEmpty(), "whether the Akoma Ntoso schema accepts the document: " + AknXsd.errors(d));
  }

  /** The document with the defect, and the asserts that it must fail, in {@code target/test-output/defects}, for a reader or another Schematron engine. Returns the file of the document. */
  private static Path writeForReading(Defect defect, Document d) throws IOException {
    Path dir = Path.of("target", "test-output", "defects");
    Files.createDirectories(dir);
    String slug = defect.name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    DOMImplementationLS ls = (DOMImplementationLS) d.getImplementation().getFeature("LS", "3.0");
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    LSOutput out = ls.createLSOutput();
    out.setEncoding("UTF-8");
    out.setByteStream(bytes);
    ls.createLSSerializer().write(d, out);
    Path file = Files.write(dir.resolve(slug + ".akn.xml"), bytes.toByteArray());
    Files.writeString(dir.resolve(slug + ".fails"), String.join("\n", new TreeSet<>(defect.failures)) + "\n");
    return file;
  }

  @Test
  void everyRuleIsBrokenByADefectOfTheTable() throws Exception {
    Set<String> rules = new TreeSet<>();
    Document sch = AknSupport.parse(Files.readString(AknSchematron.RULES));
    var asserts = sch.getElementsByTagNameNS(SCH, "assert");
    for (int i = 0; i < asserts.getLength(); i++) rules.add(((Element) asserts.item(i)).getAttribute("id"));
    Set<String> broken = new TreeSet<>();
    defects().forEach(defect -> broken.addAll(defect.failures));
    assertEquals(rules, broken, "a rule that no defect of the table breaks is a rule that no test would miss");
  }
}
