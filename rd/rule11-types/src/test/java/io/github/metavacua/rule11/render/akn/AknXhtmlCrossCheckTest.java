package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.render.LinkPolicy;
import io.github.metavacua.rule11.render.XhtmlRenderer;
import io.github.metavacua.rule11.support.Fixtures;
import io.github.metavacua.rule11.verify.ControlDocuments;
import io.github.metavacua.rule11.verify.Tool;

/**
 * {@code tools/akn_vs_xhtml.py}: that the Akoma Ntoso says what the XHTML of the same paper says. The XHTML is the format that the oracles of the rule read, so a word of the rule
 * that is wrong in the Akoma Ntoso is found as a difference from it. The program is run on documents that the renderers write, which it accepts, and on the same documents with
 * one thing changed in the Akoma Ntoso, each of which it must find, with the node and the aspect. It needs {@code python3} with lxml.
 */
class AknXhtmlCrossCheckTest {

  private static final Path SCRIPT = Path.of("tools", "akn_vs_xhtml.py");
  private static final String MATTER = "docs/court-record/matters/platform-tos-constitutional-limits";

  @BeforeEach
  void pythonWithLxmlIsNeeded() { Tool.require(Tool.PYTHON); }

  private final Rule11Composer composer = new Rule11Composer();

  /** Writes the XHTML and the Akoma Ntoso of the document into the directory, as {@code name.xhtml} and {@code name.akn.xml} (the latter after the edit); returns the Akoma Ntoso file. */
  private Path write(Path dir, String name, Document<? extends SignaturePart> document, UnaryOperator<String> edit) throws IOException {
    Files.writeString(dir.resolve(name + ".xhtml"), new XhtmlRenderer(LinkPolicy.AS_GIVEN).render(document));
    return Files.writeString(dir.resolve(name + ".akn.xml"), edit.apply(AknSupport.renderer(dir).render(document)));
  }

  private static Tool.Result check(Path... documents) {
    List<Object> arguments = new java.util.ArrayList<>(List.of(SCRIPT, "--root", AknSupport.ROOT, "--matter", MATTER));
    arguments.addAll(List.of((Object[]) documents));
    return Tool.python(arguments.toArray());
  }

  // ------------------------------------------------------------------------------------------------ the documents that the renderers write

  @Test
  void theSixControlsAndTheOtherPapersThatTheRenderersWriteSayTheSameInBothFormats(@TempDir Path dir) throws IOException {
    List<Path> written = new java.util.ArrayList<>();
    for (ControlDocuments.Control control : new ControlDocuments().all()) written.add(write(dir, control.name(), control.document(), s -> s));
    written.add(write(dir, "shape", composer.compose(AknPapers.certificationShape()), s -> s));
    written.add(write(dir, "every-mode", composer.compose(AknPapers.everyMode()), s -> s));
    written.add(write(dir, "existing-law", composer.compose(AknPapers.existingLawOnly()), s -> s));
    written.add(write(dir, "in-the-matter", composer.compose(AknPapers.evidenceInTheMatter()), s -> s));
    written.add(write(dir, "special", composer.compose(AknPapers.specialCharacters()), s -> s));
    Tool.Result result = check(written.toArray(Path[]::new));
    assertEquals(0, result.exit(), result.output());
    assertEquals(written.size(), result.output().lines().filter(line -> line.contains(": says what ")).count(), result.output());
  }

  @Test
  void theAkomaNtosoThatIsGivenIsCheckedAgainstTheXhtmlBesideItAndAFileThatIsNotThereIsExitStatus2(@TempDir Path dir) throws IOException {
    Path akn = write(dir, "paper", composer.compose(Fixtures.signed(Fixtures.everyKind())), s -> s);
    Files.delete(dir.resolve("paper.xhtml"));
    assertEquals(2, check(akn).exit());
    assertEquals(2, Tool.python(SCRIPT).exit());
    assertEquals(2, Tool.python(SCRIPT, akn).exit(), "the root and the matter are needed to say what a link names");
    assertEquals(2, Tool.python(SCRIPT, "--root", AknSupport.ROOT, "--matter", MATTER, dir.resolve("paper.xhtml")).exit(), "an Akoma Ntoso file is given");
  }

  // ------------------------------------------------------------------------------------------------ the differences

  /** A change to the Akoma Ntoso of a paper, and the difference that must be reported for it, each as the node and the aspect: {@code b_2: heading}. */
  private record Change(String name, boolean signed, String from, String to, String reported) {
    @Override public String toString() { return name; }
  }

  private static Change change(String name, String from, String to, String reported) { return new Change(name, false, from, to, reported); }

  private static Change signed(String name, String from, String to, String reported) { return new Change(name, true, from, to, reported); }

  static Stream<Change> changes() {
    return Stream.of(
        // the six that the review replaced in the Akoma Ntoso of the paper, and that the schema, the Schematron and the other checks accepted
        change("a heading of a part is another", "Representations to the Court", "Representations to the Jury", "b: heading"),
        change("the heading of the legal contentions is another", "Claims, defenses, and other legal contentions", "Whatever I like", "b_2: heading"),
        change("the label of the evidentiary support is another", "Evidentiary support", "Proof", "b_3_supported: heading"),
        change("the numeral of a section is another", "<num>(b)(2)</num>", "<num>(b)(7)</num>", "b_2: heading"),
        signed("the contact line of a signer is another", "Address, e-mail address, and telephone number:", "Contact: nobody", "a_signer_1: sentence 2"),
        change("the heading of the signature is another", "Signature", "Autograph", "a: heading"),
        // what the sentences say
        change("the purpose is another", "This paper is a test fixture.", "This paper is another.", "b_1_1: sentence 1"),
        change("a label of a sentence of a contention is another", "Evidentiary support: ", "Sources: ", "FX-F1: sentence 2"),
        change("a warrant is another", "Warranted by: a nonfrivolous argument for establishing new law", "Warranted by: no argument", "FX-L2: sentence 2"),
        change("a sentence of a contention is lost", "<p>The fixture claim is a claim that exists only to be typed.</p>", "", "FX-L1: sentences"),
        change("a sentence is added", "<p>Specifically so identified: the fixture report.</p>", "<p>Specifically so identified: the fixture report.</p><p>Added.</p>", "FX-F2: sentences"),
        signed("the state of the paper is said as another", "<docStatus>Signed</docStatus>", "<docStatus>Unsigned</docStatus>", "paper: the XHTML says that it is 'signed'"),
        change("the state of the paper is said as another (unsigned)", "<docStatus>Unsigned</docStatus>", "<docStatus>Signed</docStatus>", "paper: the XHTML says that it is 'unsigned'"),
        signed("the digest of a signature is another", "sha256:", "sha256:0", "a_signed: sentence 1"),
        // the preface
        change("the title is another", "A fixture answer in a matter that does not exist", "Another title", "preface: title"),
        change("the court is another", "The fixture court (a placeholder)", "Another court", "preface: the sentences of the identity"),
        change("the date of the paper is another", "1 January 2000", "2 January 2000", "preface: the sentences of the identity"),
        change("the date of the docDate is not the date of its text", "<docDate date=\"2000-01-01\">", "<docDate date=\"2000-01-02\">", "preface: docDate"),
        change("the number of the Work is not the id of the paper", "<FRBRnumber value=\"FX1\"/>", "<FRBRnumber value=\"FX9\"/>", "paper: the id of the paper is 'FX1'"),
        // kinds, ids and nesting
        change("the class of a paragraph is another", "class=\"legal-contention\" eId=\"part_b__sec_2__para_1\"", "class=\"factual-contention\" eId=\"part_b__sec_2__para_1\"", "FX-L1: kind"),
        change("the class of a paragraph is lost", " class=\"belief-denial\"", "", "FX-D2: kind"),
        change("an id is another", "GUID=\"FX-L1\"", "GUID=\"FX-L9\"", "FX-L1: node: the XHTML has it"),
        change("the link of a datum is another", "href=\"https://example.invalid/page\"", "href=\"https://example.invalid/other\"", "FX-F1: links"),
        change("the link of a datum names another file", "evidence/fixture.md", "evidence/other.md", "FX-F2: links"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("changes")
  void aChangeToTheAkomaNtosoIsReportedWithTheNodeAndTheAspect(Change change, @TempDir Path dir) throws IOException {
    Document<? extends SignaturePart> document = composer.compose(change.signed() ? Fixtures.signed(Fixtures.everyKind()) : Fixtures.everyKind());
    Path unchanged = write(dir, "paper", document, s -> s);
    assertEquals(0, check(unchanged).exit(), "the document is right before the change");
    String xml = Files.readString(unchanged);
    assertTrue(xml.contains(change.from()), "the Akoma Ntoso has no '" + change.from() + "':\n" + xml);
    Path changed = Files.writeString(unchanged, xml.replace(change.from(), change.to()));
    Tool.Result result = check(changed);
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains(change.reported()), "expected '" + change.reported() + "' in:\n" + result.output());
  }

  @Test
  void aChangeToTheXhtmlIsFoundAsWell(@TempDir Path dir) throws IOException {
    Path akn = write(dir, "paper", composer.compose(Fixtures.signed(Fixtures.everyKind())), s -> s);
    Path xhtml = dir.resolve("paper.xhtml");
    Files.writeString(xhtml, Files.readString(xhtml).replace("Representations to the Court", "Representations to the Jury"));
    Tool.Result result = check(akn);
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains("b: heading: the XHTML has '(b) Representations to the Jury', the Akoma Ntoso has '(b) Representations to the Court'"), result.output());
  }

  /** A change to the Akoma Ntoso that is made to its tree, and what must be reported for it. */
  private record Edit(String name, java.util.function.Consumer<org.w3c.dom.Document> edit, List<String> reported) {
    @Override public String toString() { return name; }
  }

  static Stream<Edit> edits() {
    return Stream.of(
        new Edit("a paragraph is in another subsection", d -> DomEdit.element(d, "b_3_identified").appendChild(DomEdit.element(d, "FX-F1")),
            List.of("FX-F1: parent: the XHTML has 'b_3_supported', the Akoma Ntoso has 'b_3_identified'", "b_3_supported: children", "b_3_identified: children")),
        new Edit("a node is lost", d -> DomEdit.remove(DomEdit.element(d, "FX-F3")), List.of("FX-F3: node: the XHTML has it and the Akoma Ntoso does not", "b_3_identified: children")),
        new Edit("a node is added", d -> DomEdit.append(DomEdit.element(d, "b_3_identified"), "paragraph").setAttribute("GUID", "FX-F9"),
            List.of("FX-F9: node: the Akoma Ntoso has it and the XHTML does not", "b_3_identified: children")),
        new Edit("a paragraph is a section", d -> d.renameNode(DomEdit.element(d, "FX-L1"), AknSupport.AKN, "section"),
            List.of("FX-L1: element: the node is a paragraph of the XHTML, and a section in the main body")),
        new Edit("a block container of the signature is a section of the main body", d -> d.renameNode(DomEdit.element(d, "a_unsigned"), AknSupport.AKN, "paragraph"),
            List.of("a_unsigned: element: the node is a paragraph of the XHTML, and a paragraph in the conclusions")),
        new Edit("a datum is not a link", d -> DomEdit.unwrap(AknSupport.elements(DomEdit.element(d, "FX-F2"), "ref").get(0)), List.of("FX-F2: links")),
        new Edit("a link is added to a datum that has none", d -> DomEdit.append(DomEdit.sentences(d, "FX-L2").get(0), "ref").setAttribute("href", "https://example.invalid/x"),
            List.of("FX-L2: links")),
        new Edit("a sentence of the preface is not the identity's", d -> DomEdit.remove(AknSupport.children(AknSupport.elements(d, "preface").get(0), "p").getLast()),
            List.of("preface: the sentences of the identity")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("edits")
  void anEditOfTheTreeOfTheAkomaNtosoIsReportedWithTheNodeAndTheAspect(Edit edit, @TempDir Path dir) throws IOException {
    Path file = write(dir, "paper", composer.compose(Fixtures.everyKind()), s -> s);
    org.w3c.dom.Document d = AknSupport.parse(Files.readString(file));
    edit.edit().accept(d);
    Files.writeString(file, AknSupport.xml(d));
    Tool.Result result = check(file);
    assertEquals(1, result.exit(), result.output());
    for (String reported : edit.reported()) assertTrue(result.output().contains(reported), "expected '" + reported + "' in:\n" + result.output());
  }
}
