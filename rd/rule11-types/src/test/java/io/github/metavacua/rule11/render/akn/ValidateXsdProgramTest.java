package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.support.Fixtures;
import io.github.metavacua.rule11.verify.Tool;

/**
 * {@code tools/ValidateXsd.java}, the program that {@code run.sh} runs to validate the Akoma Ntoso against the OASIS schema with the JDK's validator: a program
 * that cannot fail is not a check, so each verdict, and the exit status that makes {@code run.sh} stop, is tried on documents that are valid and documents that are not.
 */
class ValidateXsdProgramTest {

  private static final String PROGRAM = Path.of("tools", "ValidateXsd.java").toString();
  private static final String SCHEMA = AknXsd.DEFAULT;

  private static Tool.Result validate(Object... documents) {
    List<String> command = new ArrayList<>(List.of("java", PROGRAM, SCHEMA));
    for (Object document : documents) command.add(document.toString());
    return Tool.run(command);
  }

  private static Path write(Path dir, String name, String xml) throws IOException { return Files.writeString(dir.resolve(name), xml); }

  private static String fixture() { return AknSupport.renderer().render(new Rule11Composer().compose(Fixtures.signed(Fixtures.everyKind()))); }

  @Test
  void aDocumentThatIsValidIsReportedValidAndTheExitStatusIs0(@TempDir Path dir) throws IOException {
    Path document = write(dir, "valid.akn.xml", fixture());
    Tool.Result result = validate(document);
    assertEquals(0, result.exit(), result.output());
    assertTrue(result.output().contains(document + ": VALID"), result.output());
  }

  @Test
  void aDocumentThatIsNotValidIsReportedWithEveryProblemAndTheExitStatusIs1(@TempDir Path dir) throws IOException {
    Path document = write(dir, "invalid.akn.xml", fixture().replace("<doc name=\"rule-11-certification\">", "<doc>").replace("<mainBody>", "<mainBody><noSuchElement/>"));
    Tool.Result result = validate(document);
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains(document + ": 2 problem(s):"), result.output());
    assertTrue(result.output().contains("noSuchElement"), result.output());
    assertTrue(result.output().contains("'name'"), result.output());
  }

  @Test
  void everyDocumentIsGivenItsOwnVerdictAndOneThatIsNotValidFailsTheRun(@TempDir Path dir) throws IOException {
    Path valid = write(dir, "a-valid.akn.xml", fixture());
    Path invalid = write(dir, "b-invalid.akn.xml", fixture().replace("<mainBody>", "<mainBody><noSuchElement/>"));
    Path notXml = write(dir, "c-not-xml.akn.xml", "<akomaNtoso");
    Tool.Result result = validate(valid, invalid, notXml);
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains(valid + ": VALID"), result.output());
    assertTrue(result.output().contains(invalid + ": 1 problem(s):"), result.output());
    assertTrue(result.output().contains(notXml + ": 1 problem(s):"), result.output());
    assertTrue(result.output().contains("FATAL"), result.output());
  }

  @Test
  void aSchemaAndADocumentAreNeeded() {
    assertEquals(2, Tool.run(List.of("java", PROGRAM)).exit());
    assertEquals(2, Tool.run(List.of("java", PROGRAM, SCHEMA)).exit());
  }
}
