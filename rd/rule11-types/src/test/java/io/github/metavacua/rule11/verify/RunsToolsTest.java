package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.render.LinkPolicy;
import io.github.metavacua.rule11.render.XhtmlRenderer;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * Runs the independent oracles on the control documents: the RELAX NG grammar generated from the Java types (read by lxml and by xmllint), the Schematron
 * and the Python assertions written from the text of the rule, and the mutation harness that shows each of them rejects what it should. A test fails if a
 * tool reports a violation, and fails if python3 with lxml or xmllint is not on this machine, with the way to opt out (see {@link Tool#require(Tool.Need)}).
 */
class RunsToolsTest {

  private static final Path CONTROLS = FixtureDocumentsTest.DIRECTORY;
  private static final Path REPORT = Path.of("target", "mutation-report.txt");
  /** Where the documents that are broken on purpose are kept: not among the controls, which every oracle must accept. */
  private static final Path BROKEN = Path.of("target", "broken-documents");

  @BeforeAll
  static void writeTheControls() throws IOException { new ControlDocuments().write(CONTROLS); }

  /** The oracles need python3 with lxml, and the grammar is run by libxml2's xmllint as well. */
  private static void needTheOracles() {
    Tool.require(Tool.PYTHON);
    Tool.require(Tool.XMLLINT);
  }

  private List<String> controls() {
    List<String> out = new ArrayList<>();
    for (String name : new ControlDocuments().names()) out.add(CONTROLS.resolve(name + ".xhtml").toString());
    return out;
  }

  @Test
  void everyOracleAcceptsEveryControlDocument() throws Exception {
    needTheOracles();
    List<String> command = new ArrayList<>(List.of("python3", "-I", "tools/structure_check.py", "--all"));
    command.addAll(controls());
    Tool.Result r = Tool.run(command);
    assertEquals(0, r.exit(), r.output());
    assertTrue(r.output().contains("0 rejected"), r.output());
    String oracles = "rng-lxml, rng-xmllint, schematron, structure";
    for (String name : new ControlDocuments().names()) {
      assertTrue(r.output().contains(name + ".xhtml: accepted by " + oracles), name + " is accepted by every oracle that runs (" + oracles + "):\n" + r.output());
    }
  }

  @Test
  void xmllintAndLxmlAgreeThatTheControlsFollowTheGrammar() throws Exception {
    Tool.require(Tool.XMLLINT);
    for (String control : controls()) {
      Tool.Result r = Tool.run(List.of("xmllint", "--noout", "--relaxng", "spec/rule11-document.rng", control));
      assertEquals(0, r.exit(), control + ": " + r.output());
    }
  }

  /** The messages that an oracle printed, of a document that it rejected: {@code "  oracle: message"}. */
  private static List<String> messagesOf(String oracle, String output) { return output.lines().filter(l -> l.startsWith("  " + oracle + ": ")).toList(); }

  @Test
  void aDocumentThatDoesNotWarrantItsContentionIsRejectedByTheSchematronAndByTheStructureCheck() throws Exception {
    needTheOracles();
    Files.createDirectories(BROKEN);
    Path broken = BROKEN.resolve("broken-warrant.xhtml");
    String xml = Files.readString(CONTROLS.resolve("fixture-unsigned.xhtml"));
    String label = ">Warranted by<";
    assertTrue(xml.contains(label), "the fixture has a warrant");
    Files.writeString(broken, xml.replace(label, ">Justified by<"));
    Tool.Result r = Tool.run(List.of("python3", "-I", "tools/structure_check.py", "--all", broken.toString()));
    assertEquals(1, r.exit(), "a document whose warrant says 'Justified by' is rejected:\n" + r.output());
    assertTrue(r.output().contains("REJECTED by"), r.output());
    assertTrue(r.output().contains("schematron") && r.output().contains("structure"), "the Schematron (no sentence is labelled 'Warranted by') and the structure check ('Justified by' is not in the rule) both reject it:\n" + r.output());
    for (String oracle : List.of("schematron", "structure")) {
      List<String> messages = messagesOf(oracle, r.output());
      assertTrue(!messages.isEmpty(), oracle + " says why:\n" + r.output());
      for (String line : messages) assertTrue(line.startsWith("  " + oracle + ": Rule 11(b)(2) ["), "every message of " + oracle + " cites the provision it violates, (b)(2): " + line);
    }
  }

  @Test
  void everyViolationThatTheSchematronAndTheStructureCheckReportCitesAProvisionOfTheRule() throws Exception {
    needTheOracles();
    Files.createDirectories(BROKEN);
    Path broken = BROKEN.resolve("broken-state.xhtml");
    String xml = Files.readString(CONTROLS.resolve("fixture-signed.xhtml"));
    Files.writeString(broken, xml.replace("data-state=\"signed\"", "data-state=\"unsigned\""));
    Tool.Result r = Tool.run(List.of("python3", "-I", "tools/structure_check.py", "--all", broken.toString()));
    assertEquals(1, r.exit(), r.output());
    List<String> messages = messagesOf("schematron", r.output());
    assertTrue(messages.size() >= 2, "a document that says it is unsigned over the signature part of a signed paper has several violations, which the Schematron states:\n" + r.output());
    for (String m : messages) assertTrue(m.matches("  schematron: Rule 11(\\([a-d0-9]+\\))* \\[[a-z0-9.A-Z]+\\]: .*"), "a message begins with the provision it violates: " + m);
    for (String m : messagesOf("structure", r.output())) assertTrue(m.matches("  structure: Rule 11(\\([a-d0-9]+\\))* \\[[a-z0-9.A-Z]+\\] .*"), "a message begins with the provision it violates: " + m);
  }

  /**
   * A signed paper whose purpose has a carriage return and a line feed, a tab and a lone carriage return, written by the XHTML renderer: the file keeps the
   * carriage returns as character references, so that every parser reads the text that was signed. A file with a raw carriage return, which is what a writer
   * that does not escape it gives, is read with a line feed instead, and the digest that the paper carries is not the digest of what is then read.
   */
  @Test
  void theDigestOfAPurposeThatHasACarriageReturnIsRecomputedByThePythonOracleFromTheFileAndAFileThatLosesTheCarriageReturnIsRejected() throws Exception {
    needTheOracles();
    Path directory = Path.of("target", "carriage-return-documents");
    Files.createDirectories(directory);
    var document = new Rule11Composer().compose(Fixtures.signed(Fixtures.withPurpose("line one\r\nline two\tend\rlast")));
    String xhtml = new XhtmlRenderer(LinkPolicy.AS_GIVEN).render(document);
    assertTrue(xhtml.contains("line one&#13;\nline two\tend&#13;last"), xhtml);
    Path kept = Files.writeString(directory.resolve("carriage-return-signed.xhtml"), xhtml);
    Tool.Result accepted = Tool.run(List.of("python3", "-I", "tools/structure_check.py", "--all", kept.toString()));
    assertEquals(0, accepted.exit(), accepted.output());
    assertTrue(accepted.output().contains("0 rejected"), accepted.output());
    Path lost = Files.writeString(directory.resolve("carriage-return-lost.xhtml"), xhtml.replace("&#13;", "\r"));
    Tool.Result rejected = Tool.run(List.of("python3", "-I", "tools/structure_check.py", lost.toString()));
    assertEquals(1, rejected.exit(), "a file that a parser reads without the carriage returns does not have the digest that was signed:\n" + rejected.output());
    assertTrue(rejected.output().contains("digest"), rejected.output());
  }

  @Test
  void theOutlineIsVerbatimInTheRuleInOrder() throws Exception {
    Tool.require(Tool.PYTHON);
    Tool.Result r = Tool.run(List.of("python3", "-I", "tools/check_outline.py", "sources/frcp11.txt", "spec/rule11-outline.tsv"));
    assertEquals(0, r.exit(), r.output());
    assertTrue(r.output().contains("problems=0"), r.output());
  }

  @Test
  void theMutationHarnessFailsWhenAControlIsRejected() throws Exception {
    needTheOracles();
    Path controls = BROKEN.resolve("controls");
    Files.createDirectories(controls);
    Files.writeString(controls.resolve("broken-control.xhtml"), Files.readString(CONTROLS.resolve("fixture-unsigned.xhtml")).replace(">Warranted by<", ">Justified by<"));
    Tool.Result r = Tool.run(List.of("python3", "-I", "tools/mutate.py", "--controls", controls.toString(), "--only", "reorder-the-paragraphs-of-b", "--report", BROKEN.resolve("report.txt").toString()));
    assertEquals(1, r.exit(), "a harness whose control is rejected by an oracle reports it and fails:\n" + r.output());
    assertTrue(r.output().contains("PROBLEM: the control broken-control is rejected by"), r.output());
  }

  @Test
  void theMutationHarnessShowsThatEachOracleRejectsWhatItShouldAndAcceptsTheControls() throws Exception {
    needTheOracles();
    Files.deleteIfExists(REPORT);
    Tool.Result r = Tool.run(List.of("python3", "-I", "tools/mutate.py"));
    assertEquals(0, r.exit(), r.output());
    assertTrue(Files.exists(REPORT), "the harness writes " + REPORT);
    String report = Files.readString(REPORT);
    assertTrue(report.contains("RESULT: every declaration holds"), report);
    assertTrue(report.contains("accepted by all"), "the controls are accepted: " + report);
    long mutations = report.lines().filter(l -> l.startsWith("  ") && l.contains("REJ") && !l.contains("valid: ")).map(l -> l.trim().split("\\s+")[0]).distinct().count();
    assertTrue(mutations >= 30, "at least thirty distinct mutations were applied: " + mutations);
    List<String[]> operators = report.lines().filter(l -> l.matches("  [a-z-]+ +[0-9]+ +[0-9]+ +[0-9]+")).map(l -> l.trim().split("\\s+")).toList();
    assertEquals(List.of("add-attribute", "alter-text", "change-attribute", "delete", "delete-attribute", "empty-text", "rename", "swap"), operators.stream().map(o -> o[0]).toList(),
        "every generic operator ran:\n" + report);
    for (String[] operator : operators) {
      assertTrue(Integer.parseInt(operator[1]) > 0, "the operator " + operator[0] + " made mutants that the oracles were run on");
      assertEquals(Integer.parseInt(operator[1]), Integer.parseInt(operator[2]) + Integer.parseInt(operator[3]), "every mutant of " + operator[0] + " is rejected, or is one that no oracle could see");
    }
    assertTrue(report.contains("ASSERTIONS OF THE SCHEMATRON"), "the report says which assertions of the Schematron no case made fail");
    assertTrue(report.contains("extension point"), "the report says where the third oracle goes");
  }
}
