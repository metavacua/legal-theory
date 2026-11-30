package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.metavacua.rule11.compose.Rule11Composer;

/**
 * {@code tools/roundtrip.py}: that what the repository's certification says is what the regenerated Akoma Ntoso says. The script is run as a program, on a
 * hand-made pair of small files and on the renderer's own output, and it is run only where {@code python3} with lxml is.
 */
class RoundtripScriptTest {

  private static final Path SCRIPT = Path.of("tools", "roundtrip.py");

  @BeforeAll
  static void pythonWithLxmlIsNeeded() {
    assumeTrue(Python.hasLxml(), "python3 with lxml is not available here, so tools/roundtrip.py is not run");
  }

  private static String resource(String name) throws IOException {
    try (InputStream in = RoundtripScriptTest.class.getResourceAsStream("/akn/" + name)) {
      if (in == null) throw new IllegalStateException("the test resource akn/" + name + " is missing");
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  /** The original certification of the hand-made pair, written to {@code dir}. */
  private static Path original(Path dir) throws IOException {
    return Files.writeString(dir.resolve("original.akn.xml"), resource("roundtrip-original.akn.xml"));
  }

  /** The regenerated file of the hand-made pair with one change made to it. */
  private static Path regenerated(Path dir, String from, String to) throws IOException {
    String xml = resource("roundtrip-regenerated.akn.xml");
    assertTrue(xml.contains(from), "the hand-made file has no '" + from + "'");
    return Files.writeString(dir.resolve("regenerated.akn.xml"), xml.replace(from, to));
  }

  // ------------------------------------------------------------------------------------------------ the pair has no difference

  @Test
  void theHandMadePairHasNoDifference(@TempDir Path dir) throws IOException {
    Path regenerated = Files.writeString(dir.resolve("regenerated.akn.xml"), resource("roundtrip-regenerated.akn.xml"));
    Python.Result result = Python.script(SCRIPT, original(dir), regenerated);
    assertEquals(0, result.exitStatus(), result.output());
    assertEquals("paragraphs compared: 6 | differences: 0", result.lastLine());
    assertTrue(result.output().contains("not carried (not differences): 1 refs inside contention texts, 1 sql blocks"), result.output());
  }

  @Test
  void whatTheRendererWritesForThePaperHasNoDifferenceFromTheOriginalThatPaperWasLiftedFrom(@TempDir Path dir) throws IOException {
    Path regenerated = Files.writeString(dir.resolve("rendered.akn.xml"), AknSupport.renderer().render(new Rule11Composer().compose(AknPapers.certificationShape())));
    Python.Result result = Python.script(SCRIPT, original(dir), regenerated);
    assertEquals(0, result.exitStatus(), result.output());
    assertEquals("paragraphs compared: 6 | differences: 0", result.lastLine());
  }

  @Test
  void theHandMadeFilesAreWhatTheyClaimToBe() throws IOException {
    assertEquals(List.of(), AknXsd.errors(resource("roundtrip-original.akn.xml")), "the original, in the layout of the repository's certification, is valid Akoma Ntoso");
    String regenerated = resource("roundtrip-regenerated.akn.xml");
    assertEquals(List.of(), AknXsd.errors(regenerated), "the regenerated file is valid Akoma Ntoso");
    assertEquals(List.of(), new AknSchematron().failures(AknSupport.parse(regenerated)), "the regenerated file satisfies the rules of Rule 11");
    String rendered = AknSupport.renderer().render(new Rule11Composer().compose(AknPapers.certificationShape()));
    assertEquals(sentencesOf(rendered), sentencesOf(regenerated), "the hand-made file says what the renderer says for the same paper");
  }

  private static List<String> sentencesOf(String xml) {
    return AknSupport.elements(AknSupport.parse(xml), "p").stream().map(p -> p.getTextContent()).toList();
  }

  @Test
  void aChangeOfLayoutOnlyIsNotADifference(@TempDir Path dir) throws IOException {
    String twoWarrants = "<p>Warranted by: existing law (Fixture Code section 1 (a placeholder)).</p>\n              <p>Warranted by: a nonfrivolous argument";
    Python.Result merged = Python.script(SCRIPT, original(dir), regenerated(dir, twoWarrants, "<p>Warranted by: existing law, and a nonfrivolous argument"));
    assertEquals(0, merged.exitStatus(), "the two warrants of a contention in one sentence: " + merged.output());
    Python.Result noAnchors = Python.script(SCRIPT, original(dir), regenerated(dir, "<p>Existing law: <ref href=\"https://example.invalid/fixture-v-fixture\">Fixture v. Fixture, 1 F. Supp. 1 (a placeholder)</ref>.</p>", ""));
    assertEquals(0, noAnchors.exitStatus(), "the existing law an argument builds on is not a warrant: " + noAnchors.output());
    Python.Result reworded = Python.script(SCRIPT, original(dir), regenerated(dir, "<heading>Claims, defenses, and other legal contentions</heading>", "<heading>Anything</heading>"));
    assertEquals(0, reworded.exitStatus(), "the heading of a section is not content of a contention: " + reworded.output());
  }

  // ------------------------------------------------------------------------------------------------ the differences

  private record Difference(String name, String from, String to, String reported) {
    @Override public String toString() { return name; }
  }

  static Stream<Difference> differences() {
    return Stream.of(
        new Difference("a contention's text is changed", "The fixture conduct is within it.", "The fixture conduct is outside it.", "rule11b2_para_1: text differs"),
        new Difference("a warrant's words are changed", "extending the fixture rule to automated fixtures.", "reversing the fixture rule to automated fixtures.",
            "rule11b2_para_1: warrant differs: words only in the original: ['extending']; words only in the regenerated file: ['reversing']"),
        new Difference("a warrant is lost", "<p>Warranted by: a nonfrivolous argument for establishing new law.</p>", "", "rule11b2_para_2: warrant differs"),
        new Difference("a sentence that is not a warrant is added to a legal contention", "<p>The fixture law has no precedent.</p>",
            "<p>The fixture law has no precedent.</p><p>Therefore it wins.</p>", "neither a warrant nor existing law: 'Therefore it wins.'"),
        new Difference("a class is changed", "class=\"factual-contention\"", "class=\"legal-contention\"", "rule11b3_para_1: class differs"),
        new Difference("a refersTo is changed", "refersTo=\"#new-law\"", "refersTo=\"#extension-of-law\"", "rule11b2_para_2: refersTo differs"),
        new Difference("a refersTo is lost", " refersTo=\"#new-law\"", "", "rule11b2_para_2: refersTo differs"),
        new Difference("an evidence ref is lost", "<ref href=\"https://example.invalid/terms\">the fixture terms</ref>", "the fixture terms",
            "rule11b3_para_1: evidence differs: hrefs of the original that the regenerated file lacks: ['https://example.invalid/terms']"),
        new Difference("an evidence ref points elsewhere", "<ref href=\"evidence/fixture-findings.md\">the matter's findings 1 and 2</ref>",
            "<ref href=\"evidence/other.md\">the matter's findings 1 and 2</ref>", "rule11b3_para_1: evidence differs"),
        new Difference("the source of an anticipated contention is lost", "<ref href=\"evidence/fixture-findings.md\">position 6</ref>", "position 6", "rule11b3_para_2: evidence differs"),
        new Difference("a heading is changed", "<heading>The fixture law is new.</heading>", "<heading>The fixture law is old.</heading>", "rule11b2_para_2: num/heading differs"),
        new Difference("a number is changed", "<num>2.</num>\n            <heading>The fixture law is new.</heading>", "<num>7.</num>\n            <heading>The fixture law is new.</heading>",
            "rule11b2_para_2: num/heading differs"),
        new Difference("the purpose is changed", "arranged after Rule 11(b).", "arranged after Rule 12.", "(b)(1) paragraph 1: text differs"),
        new Difference("the statement of no denials is changed", "denies no factual contention of any party.", "denies every factual contention of every party.", "(b)(4) paragraph 1: text differs"),
        new Difference("a paragraph of the original is not in the regenerated file", "eId=\"rule11b2_para_2\"", "eId=\"rule11b2_para_9\"", "rule11b2_para_2: MISSING"),
        new Difference("a paragraph of the regenerated file is not in the original", "eId=\"rule11b2_para_2\"", "eId=\"rule11b2_para_9\"", "rule11b2_para_9: EXTRA"),
        new Difference("the paragraph of no denials is replaced by a denial", "<paragraph eId=\"b_4_none\">", "<paragraph eId=\"b_4_none\" class=\"warranted-denial\">", "EXTRA"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("differences")
  void aDifferenceInContentIsReportedWithTheParagraphAndTheAspect(Difference difference, @TempDir Path dir) throws IOException {
    Python.Result result = Python.script(SCRIPT, original(dir), regenerated(dir, difference.from, difference.to));
    assertEquals(1, result.exitStatus(), result.output());
    assertTrue(result.output().contains(difference.reported), "expected '" + difference.reported + "' in:\n" + result.output());
    assertTrue(result.lastLine().startsWith("paragraphs compared: ") && !result.lastLine().endsWith("differences: 0"), result.lastLine());
  }

  @Test
  void aDifferenceInTheOriginalIsFoundAsWell(@TempDir Path dir) throws IOException {
    Path regenerated = Files.writeString(dir.resolve("regenerated.akn.xml"), resource("roundtrip-regenerated.akn.xml"));
    Path original = Files.writeString(dir.resolve("original.akn.xml"),
        resource("roundtrip-original.akn.xml").replace("Warrant: a nonfrivolous argument for establishing new law.", "Warrant: a nonfrivolous argument for establishing old law."));
    Python.Result result = Python.script(SCRIPT, original, regenerated);
    assertEquals(1, result.exitStatus(), result.output());
    assertTrue(result.output().contains("rule11b2_para_2: warrant differs: words only in the original: ['old']; words only in the regenerated file: ['new']"), result.output());
  }

  // ------------------------------------------------------------------------------------------------ what the script cannot do

  @Test
  void aWrongNumberOfArgumentsAFileThatIsNotThereAndXmlThatIsBrokenAreExitStatus2(@TempDir Path dir) throws IOException {
    assertEquals(2, Python.script(SCRIPT).exitStatus());
    assertEquals(2, Python.script(SCRIPT, original(dir)).exitStatus());
    assertEquals(2, Python.script(SCRIPT, original(dir), dir.resolve("absent.xml")).exitStatus());
    Path broken = Files.writeString(dir.resolve("broken.xml"), "<akomaNtoso>");
    Python.Result result = Python.script(SCRIPT, original(dir), broken);
    assertEquals(2, result.exitStatus(), result.output());
    assertTrue(result.output().contains("cannot read a file"), result.output());
  }
}
