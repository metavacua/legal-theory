package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.render.FileRelativeLinks;
import io.github.metavacua.rule11.verify.Tool;

/**
 * {@code tools/roundtrip.py}: that what the repository's certification says is what the regenerated Akoma Ntoso says. The script is run as a program, on a
 * hand-made pair of small files and on the renderer's own output, and it needs {@code python3} with lxml.
 */
class RoundtripScriptTest {

  private static final Path SCRIPT = Path.of("tools", "roundtrip.py");

  @BeforeEach
  void pythonWithLxmlIsNeeded() { Tool.require(Tool.PYTHON); }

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
    Tool.Result result = Tool.python(SCRIPT, original(dir), regenerated);
    assertEquals(0, result.exit(), result.output());
    assertEquals("paragraphs compared: 6 | differences: 0", result.lastLine());
    assertTrue(result.output().contains("not carried (not differences): 1 refs inside contention texts, 1 sql blocks"), result.output());
  }

  /** The layout of the repository: the original certification is in the matter's directory, and the file that the renderer writes is in another directory, with its links relative to it. */
  @Test
  void whatTheRendererWritesForThePaperHasNoDifferenceFromTheOriginalThatPaperWasLiftedFrom(@TempDir Path repository) throws IOException {
    Path matter = Files.createDirectories(repository.resolve(AknSupport.MATTER_DIRECTORY));
    Path generated = Files.createDirectories(repository.resolve("rd/rule11-types/generated"));
    AknRenderer renderer = new AknRenderer(AknSupport.metaXml(), new AknOptions(Optional.of(new MetaReference("proponent")), new FileRelativeLinks(repository, matter, generated)));
    Path regenerated = Files.writeString(generated.resolve("rendered.akn.xml"), renderer.render(new Rule11Composer().compose(AknPapers.certificationShape())));
    Tool.Result result = Tool.python(SCRIPT, original(matter), regenerated);
    assertEquals(0, result.exit(), result.output());
    assertEquals("paragraphs compared: 6 | differences: 0", result.lastLine());
    assertTrue(Files.readString(regenerated).contains("href=\"../../../" + AknSupport.MATTER_DIRECTORY + "evidence/fixture-findings.md\""), "the regenerated file spells the link as its directory needs it");
  }

  @Test
  void anHrefIsComparedByTheFileItNamesFromItsOwnDirectoryAndNotByItsSpelling(@TempDir Path dir) throws IOException {
    Path original = original(dir);
    Path sub = Files.createDirectories(dir.resolve("sub"));
    String xml = resource("roundtrip-regenerated.akn.xml");
    Path samefile = Files.writeString(sub.resolve("regenerated.akn.xml"), xml.replace("href=\"evidence/fixture-findings.md\"", "href=\"../evidence/fixture-findings.md\""));
    Tool.Result same = Tool.python(SCRIPT, original, samefile);
    assertEquals(0, same.exit(), "the original's evidence/fixture-findings.md, and ../evidence/fixture-findings.md from the directory below it, are one file: " + same.output());
    Path other = Files.writeString(sub.resolve("other.akn.xml"), xml);
    Tool.Result different = Tool.python(SCRIPT, original, other);
    assertEquals(1, different.exit(), "the same spelling from the directory below names another file: " + different.output());
    assertTrue(different.output().contains("evidence differs: hrefs of the original that the regenerated file lacks: ['evidence/fixture-findings.md']"), different.output());
  }

  @Test
  void aChangeOfLayoutOnlyIsNotADifference(@TempDir Path dir) throws IOException {
    String twoWarrants = "<p>Warranted by: existing law (Fixture Code section 1 (a placeholder)).</p>\n              <p>Warranted by: a nonfrivolous argument";
    Tool.Result merged = Tool.python(SCRIPT, original(dir), regenerated(dir, twoWarrants, "<p>Warranted by: existing law, and a nonfrivolous argument"));
    assertEquals(0, merged.exit(), "the two warrants of a contention in one sentence: " + merged.output());
    Tool.Result noAnchors = Tool.python(SCRIPT, original(dir), regenerated(dir, "<p>Existing law: <ref eId=\"part_b__sec_2__para_1__ref_1\" href=\"https://example.invalid/fixture-v-fixture\">Fixture v. Fixture, 1 F. Supp. 1 (a placeholder)</ref>.</p>", ""));
    assertEquals(0, noAnchors.exit(), "the existing law an argument builds on is not a warrant: " + noAnchors.output());
    Tool.Result reworded = Tool.python(SCRIPT, original(dir), regenerated(dir, "<heading eId=\"part_b__sec_2__heading\">Claims, defenses, and other legal contentions</heading>", "<heading eId=\"part_b__sec_2__heading\">Anything</heading>"));
    assertEquals(0, reworded.exit(), "the heading of a section is not content of a contention: " + reworded.output());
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
        new Difference("an evidence ref is lost", "<ref eId=\"part_b__sec_3__subsec_1__para_1__ref_2\" href=\"https://example.invalid/terms\">the fixture terms</ref>", "the fixture terms",
            "rule11b3_para_1: evidence differs: hrefs of the original that the regenerated file lacks: ['https://example.invalid/terms']"),
        new Difference("an evidence ref points elsewhere", "<ref eId=\"part_b__sec_3__subsec_1__para_1__ref_1\" href=\"evidence/fixture-findings.md\">the matter's findings 1 and 2</ref>",
            "<ref eId=\"part_b__sec_3__subsec_1__para_1__ref_1\" href=\"evidence/other.md\">the matter's findings 1 and 2</ref>", "rule11b3_para_1: evidence differs"),
        new Difference("the source of an anticipated contention is lost", "<ref eId=\"part_b__sec_3__subsec_2__para_2__ref_1\" href=\"evidence/fixture-findings.md\">position 6</ref>", "position 6", "rule11b3_para_2: evidence differs"),
        new Difference("a heading is changed", "<heading eId=\"part_b__sec_2__para_2__heading\">The fixture law is new.</heading>", "<heading eId=\"part_b__sec_2__para_2__heading\">The fixture law is old.</heading>", "rule11b2_para_2: num/heading differs"),
        new Difference("a number is changed", "<num>2.</num>\n            <heading eId=\"part_b__sec_2__para_2__heading\">The fixture law is new.</heading>", "<num>7.</num>\n            <heading eId=\"part_b__sec_2__para_2__heading\">The fixture law is new.</heading>",
            "rule11b2_para_2: num/heading differs"),
        new Difference("the purpose is changed", "arranged after Rule 11(b).", "arranged after Rule 12.", "(b)(1) paragraph 1: text differs"),
        new Difference("the statement of no denials is changed", "denies no factual contention of any party.", "denies every factual contention of every party.", "(b)(4) paragraph 1: text differs"),
        new Difference("a paragraph of the original is not in the regenerated file", "GUID=\"rule11b2_para_2\"", "GUID=\"rule11b2_para_9\"", "rule11b2_para_2: MISSING"),
        new Difference("a paragraph of the regenerated file is not in the original", "GUID=\"rule11b2_para_2\"", "GUID=\"rule11b2_para_9\"", "rule11b2_para_9: EXTRA"),
        new Difference("the paragraph of no denials is replaced by a denial", "<paragraph GUID=\"b_4_none\" eId=\"part_b__sec_4__para_1\">", "<paragraph GUID=\"b_4_none\" eId=\"part_b__sec_4__para_1\" class=\"warranted-denial\">", "EXTRA"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("differences")
  void aDifferenceInContentIsReportedWithTheParagraphAndTheAspect(Difference difference, @TempDir Path dir) throws IOException {
    Tool.Result result = Tool.python(SCRIPT, original(dir), regenerated(dir, difference.from, difference.to));
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains(difference.reported), "expected '" + difference.reported + "' in:\n" + result.output());
    assertTrue(result.lastLine().startsWith("paragraphs compared: ") && !result.lastLine().endsWith("differences: 0"), result.lastLine());
  }

  @Test
  void aDifferenceInTheOriginalIsFoundAsWell(@TempDir Path dir) throws IOException {
    Path regenerated = Files.writeString(dir.resolve("regenerated.akn.xml"), resource("roundtrip-regenerated.akn.xml"));
    Path original = Files.writeString(dir.resolve("original.akn.xml"),
        resource("roundtrip-original.akn.xml").replace("Warrant: a nonfrivolous argument for establishing new law.", "Warrant: a nonfrivolous argument for establishing old law."));
    Tool.Result result = Tool.python(SCRIPT, original, regenerated);
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains("rule11b2_para_2: warrant differs: words only in the original: ['old']; words only in the regenerated file: ['new']"), result.output());
  }

  // ------------------------------------------------------------------------------------------------ what the script cannot do

  @Test
  void aWrongNumberOfArgumentsAFileThatIsNotThereAndXmlThatIsBrokenAreExitStatus2(@TempDir Path dir) throws IOException {
    assertEquals(2, Tool.python(SCRIPT).exit());
    assertEquals(2, Tool.python(SCRIPT, original(dir)).exit());
    assertEquals(2, Tool.python(SCRIPT, original(dir), dir.resolve("absent.xml")).exit());
    Path broken = Files.writeString(dir.resolve("broken.xml"), "<akomaNtoso>");
    Tool.Result result = Tool.python(SCRIPT, original(dir), broken);
    assertEquals(2, result.exit(), result.output());
    assertTrue(result.output().contains("cannot read a file"), result.output());
  }
}
