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

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.support.Fixtures;
import io.github.metavacua.rule11.verify.ControlDocuments;

/**
 * The table of the defects that the Schematron rules of {@code spec/rule11-akn.sch} must find: for each rule, a document made wrong in one way, as an edit of the
 * DOM of a right one. Both the tests of the rules and the comparison of the two Schematron engines read it.
 */
final class AknDefects {

  private static final Rule11Composer COMPOSER = new Rule11Composer();

  private AknDefects() { }

  /** The Akoma Ntoso document that the renderer writes for the paper, with the metadata of the fixtures, as a DOM. */
  static Document akn(Paper<Frcp11> paper) { return AknSupport.parse(AknSupport.renderer().render(COMPOSER.compose(paper))); }

  /** The documents that are right, by name: every rule passes each. They fill every alternative of the document, and one has the metadata of the repository's own certification. */
  static Map<String, Document> right() throws IOException {
    Map<String, Document> right = new LinkedHashMap<>();
    right.put("every kind, unsigned", akn(Fixtures.everyKind()));
    right.put("every kind, signed", akn(Fixtures.signed(Fixtures.everyKind())));
    right.put("the smallest, unsigned", akn(Fixtures.smallest()));
    right.put("the smallest, signed", akn(Fixtures.signed(Fixtures.smallest())));
    right.put("no denials stated", akn(AknPapers.noDenialsStated()));
    right.put("existing law only", akn(AknPapers.existingLawOnly()));
    right.put("every mode of a nonfrivolous argument", akn(AknPapers.everyMode()));
    for (ControlDocuments.Control control : new ControlDocuments().all()) {
      right.put("control " + control.name(), AknSupport.parse(AknSupport.renderer().render(control.document())));
    }
    AknRenderer real = AknSupport.renderer(AknSupport.originalMeta());
    right.put("with the metadata of the repository's own certification", AknSupport.parse(real.render(COMPOSER.compose(Fixtures.signed(Fixtures.everyKind())))));
    return right;
  }

  /** The document of the defect: the right document that the defect is seeded into, with the edit made. */
  static Document with(Defect defect) {
    Document d = akn(defect.signed() ? Fixtures.signed(Fixtures.everyKind()) : Fixtures.everyKind());
    defect.edit().accept(d);
    return d;
  }

  /**
   * A defect: a name, whether it is seeded into the signed fixture or the unsigned one, the edit, the asserts that must fail, and whether the Akoma Ntoso
   * schema still accepts the document (so the defect is one that the schema cannot find).
   */
  record Defect(String name, boolean signed, boolean schemaAccepts, Consumer<Document> edit, Set<String> failures) {
    @Override public String toString() { return name; }
  }

  private static Defect defect(String name, boolean signed, boolean schemaAccepts, Consumer<Document> edit, String... failures) {
    return new Defect(name, signed, schemaAccepts, edit, Set.of(failures));
  }

  /** Moves the full stop that follows the element, which is the end of its sentence, into it. */
  private static void includeTheStop(Element e) {
    e.setTextContent(e.getTextContent() + ".");
    remove(e.getNextSibling());
  }

  private static void moveTo(Document d, String paragraph, String newParent) { element(d, newParent).appendChild(element(d, paragraph)); }

  /** Sets an attribute of the one child of the level of the identification: {@code set(d, "FRBRWork", "FRBRuri", "value", ...)}. */
  private static void set(Document d, String level, String child, String attribute, String value) {
    AknSupport.children(AknSupport.elements(d, level).get(0), child).get(0).setAttribute(attribute, value);
  }

  /** Gives an element another eId, and the elements below it the same context in theirs: the one defect is the element's own number. */
  private static void renumber(Element e, String eId) {
    String old = e.getAttribute("eId");
    for (Element below : AknSupport.elements(e, "*")) {
      if (below.getAttribute("eId").startsWith(old + "__")) below.setAttribute("eId", eId + below.getAttribute("eId").substring(old.length()));
    }
    e.setAttribute("eId", eId);
  }

  private static final String WORK = "/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX1";

  static Stream<Defect> defects() {
    return Stream.of(
        // identifiers
        defect("two elements have the same eId", false, false,
            d -> AknSupport.elements(element(d, "FX-F1"), "ref").get(1).setAttribute("eId", AknSupport.elements(element(d, "FX-F1"), "ref").get(0).getAttribute("eId")), "eid-unique"),
        defect("two elements have the same GUID", false, false,
            d -> element(d, "FX-F3").setAttribute("GUID", "FX-F2"), "guid-unique"),
        defect("an eId does not begin with the eId of its context", false, true,
            d -> AknSupport.children(element(d, "b_2"), "heading").get(0).setAttribute("eId", "part_c__sec_2__heading"), "eid-prefix-is-the-context"),
        defect("an eId does not name its element", false, true,
            d -> AknSupport.elements(element(d, "FX-L1"), "ref").get(0).setAttribute("eId", "part_b__sec_2__para_1__link_1"), "eid-element-reference"),
        defect("an element that is the only one of its name in its context has a number", false, true,
            d -> AknSupport.children(element(d, "b_2"), "heading").get(0).setAttribute("eId", "part_b__sec_2__heading_1"), "eid-number"),
        defect("an element that is one of several of its name has no number", false, true,
            d -> AknSupport.elements(element(d, "FX-L1"), "ref").get(0).setAttribute("eId", "part_b__sec_2__para_1__ref"), "eid-number"),
        defect("an element has not the number that its numeral gives", false, true,
            d -> renumber(element(d, "FX-L2"), "part_b__sec_2__para_7"), "eid-number-is-the-numeral"),
        defect("an element that has no numeral is not counted", false, true,
            d -> AknSupport.elements(element(d, "FX-L1"), "ref").get(0).setAttribute("eId", "part_b__sec_2__para_1__ref_first"), "eid-number-counts"),
        // the identification
        defect("the IRI of the Work is not the one that the convention derives", false, true,
            d -> set(d, "FRBRWork", "FRBRuri", "value", "/akn/us/doc/rule-11-certification/proponent/2000-01-01/FX9"), "work-iri"),
        defect("the component of the Work is not introduced by '/!main'", false, true,
            d -> set(d, "FRBRWork", "FRBRthis", "value", WORK + "/main"), "work-this-is-main"),
        defect("the IRI of the Expression names another date than its own", false, true,
            d -> set(d, "FRBRExpression", "FRBRuri", "value", WORK + "/eng@2000-01-02"), "expression-iri"),
        defect("the component of the Expression is not introduced by '/!main'", false, true,
            d -> set(d, "FRBRExpression", "FRBRthis", "value", WORK + "/eng@2000-01-01/main"), "expression-this-is-main"),
        defect("the IRI of the Manifestation is not the package", false, true,
            d -> set(d, "FRBRManifestation", "FRBRuri", "value", WORK + "/eng@2000-01-01/main.akn"), "manifestation-iri"),
        defect("the component of the Manifestation is not in the format that it names", false, true,
            d -> set(d, "FRBRManifestation", "FRBRformat", "value", "pdf"), "manifestation-this-is-its-format"),
        defect("the Work is dated otherwise than the paper", false, true,
            d -> AknSupport.elements(d, "docDate").get(0).setAttribute("date", "2000-01-02"), "work-date-is-the-papers"),
        defect("the Manifestation is dated otherwise than the Expression", false, true,
            d -> set(d, "FRBRManifestation", "FRBRdate", "date", "2000-01-02"), "manifestation-date-is-the-expressions"),
        defect("a level has an author who is not the proponent of the paper", false, true,
            d -> set(d, "FRBRManifestation", "FRBRauthor", "href", "#author"), "identification-author-is-the-proponent"),
        // the document and the preface
        defect("the main body has a part besides (b)", false, true,
            d -> append(AknSupport.elements(d, "mainBody").get(0), "part").setAttribute("eId", "part_3"), "main-body-parts"),
        defect("the document has no conclusions, where the signature is", false, true,
            d -> remove(AknSupport.elements(d, "conclusions").get(0)), "doc-has-conclusions"),
        defect("the conclusions hold something besides the signature", false, true,
            d -> append(AknSupport.elements(d, "conclusions").get(0), "p").setTextContent("Done."), "conclusions-signature"),
        defect("the preface does not say when the paper is presented", false, true,
            d -> unwrap(AknSupport.elements(d, "docDate").get(0)), "preface-identity", "work-date-is-the-papers"),
        defect("the preface does not say what category the paper is", false, true,
            d -> unwrap(AknSupport.elements(d, "docType").get(0)), "preface-identity"),
        defect("the preface names the court twice", false, true,
            d -> append(AknSupport.elements(d, "preface").get(0), "p").appendChild(AknSupport.elements(d, "courtType").get(0).cloneNode(true)), "preface-identity"),
        defect("the full stop that ends the sentence of the date is inside the docDate", false, true,
            d -> includeTheStop(AknSupport.elements(d, "docDate").get(0)), "preface-datum-without-stop"),
        defect("the full stop that ends the sentence of the category is inside the docType", false, true,
            d -> includeTheStop(AknSupport.elements(d, "docType").get(0)), "preface-datum-without-stop"),
        // (a) Signature
        defect("the signature part says neither that the paper is unsigned nor that it is signed", false, true,
            d -> setText(sentence(d, "a_unsigned", "Unsigned."), "Draft."), "signature-states-state"),
        defect("the state of the paper is a word that is neither Unsigned nor Signed", false, true,
            d -> AknSupport.elements(d, "docStatus").get(0).setTextContent("Draft"), "signature-states-state"),
        defect("a signed paper also says that it is unsigned", true, true,
            d -> append(append(element(d, "a_signed"), "p"), "docStatus").setTextContent("Unsigned"), "signature-states-state"),
        defect("a signed paper has no signer", true, true,
            d -> { remove(element(d, "a_signer_1")); remove(element(d, "a_signer_2")); }, "signed-has-signer"),
        defect("an unsigned paper has a signer", false, true,
            d -> element(d, "a_unsigned").setAttribute("class", "signer"), "unsigned-has-no-signer", "signer-signs"),
        defect("an unsigned paper has a signature", false, true,
            d -> append(sentence(d, "a_unsigned", "Unsigned."), "signature").setTextContent("A. Fixture"), "unsigned-has-no-signature", "signature-is-of-a-signer"),
        defect("a signer paragraph is not in the signature part", false, true,
            d -> element(d, "b_1_1").setAttribute("class", "signer"), "signer-in-signature", "signer-signs", "signer-states-contact"),
        defect("a signed paper does not say when it was signed", true, true,
            d -> unwrap(AknSupport.elements(element(d, "a_signed"), "date").get(0)), "signed-has-a-date"),
        defect("an unsigned paper has a date of a signature", false, true,
            d -> append(sentence(d, "a_unsigned", "Unsigned."), "date").setAttribute("date", "2000-01-03"), "unsigned-has-no-date"),
        defect("a signer does not sign", true, true,
            d -> unwrap(AknSupport.elements(element(d, "a_signer_1"), "signature").get(0)), "signer-signs"),
        defect("a signer signs twice", true, true,
            d -> append(sentence(d, "a_signer_1", "A. Fixture"), "signature").setTextContent("again"), "signer-signs"),
        defect("a signature is not a signer's", true, true,
            d -> append(sentence(d, "a_signed", "Signed"), "signature").setTextContent("A. Fixture"), "signature-is-of-a-signer"),
        defect("a signer does not state the contact details", true, true,
            d -> replaceInText(sentence(d, "a_signer_1", "Address, e-mail address, and telephone number:"), "Address, e-mail address, and telephone number:", "Reachable at:"),
            "signer-states-contact"),
        defect("a paragraph of the signature states nothing", false, false,
            d -> sentences(d, "a_verification").forEach(DomEdit::remove), "signature-paragraph-has-sentences"),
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
            d -> moveTo(d, "FX-L1", "b_3"), "legal-contention-in-legal-section", "eid-prefix-is-the-context"),
        // (b)(3)
        defect("a factual contention has no ref to its evidence", false, true,
            d -> unwrapRefs(element(d, "FX-F1")), "factual-contention-ref"),
        defect("a factual contention does not state its evidentiary support", false, true,
            d -> replaceInText(sentence(d, "FX-F1", "Evidentiary support"), "Evidentiary support", "Sources"), "factual-contention-support"),
        defect("a factual contention with support is among those that are identified", false, true,
            d -> moveTo(d, "FX-F1", "b_3_identified"), "factual-contention-in-supported-subsection", "identified-subsection-holds-anticipated-contentions", "eid-prefix-is-the-context"),
        defect("a factual contention that will likely have support is among those that have it", false, true,
            d -> moveTo(d, "FX-F3", "b_3_supported"), "anticipated-contention-in-identified-subsection", "supported-subsection-holds-factual-contentions", "eid-prefix-is-the-context"),
        // (b)(4)
        defect("a denial warranted on the evidence has no ref to the evidence", false, true,
            d -> unwrapRefs(element(d, "FX-D1")), "warranted-denial-ref"),
        defect("a denial warranted on the evidence is among those on belief", false, true,
            d -> moveTo(d, "FX-D1", "b_4_identified"), "warranted-denial-in-warranted-subsection", "identified-denials-subsection-holds-belief-denials", "eid-prefix-is-the-context"),
        defect("a denial on belief is among those warranted on the evidence", false, true,
            d -> moveTo(d, "FX-D2", "b_4_warranted"), "belief-denial-in-identified-subsection", "warranted-subsection-holds-warranted-denials", "eid-prefix-is-the-context"),
        // references to the metadata, and links
        defect("the proponent refers to an element that the metadata does not have", false, true,
            d -> AknSupport.elements(d, "docProponent").get(0).setAttribute("refersTo", "#nobody"), "refers-to-resolves", "identification-author-is-the-proponent"),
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
}
