package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What the two Schematron programs promise, which {@code run.sh} relies on: {@code tools/Schematron.java} (the JDK's engine) and
 * {@code tools/schematron_check.py} (lxml's) print the same lines, and end with 0 if every document passes, 1 if one fails, and 2 if the schema or a document cannot
 * be read. The rules here are the smallest that show it: an {@code a} has a {@code b} (by an abstract pattern, which the ISO pipeline has a stage for), and a {@code c} has a {@code d} and an {@code e}.
 */
class SchematronProgramsTest {

  private static final String RULES = """
      <sch:schema xmlns:sch="http://purl.oclc.org/dsdl/schematron" queryBinding="xslt1" schemaVersion="ISO19757-3">
        <sch:pattern abstract="true" id="has-child"><sch:rule context="$parent"><sch:assert test="$child">A <sch:value-of select="name()"/> has a $child.</sch:assert></sch:rule></sch:pattern>
        <sch:pattern is-a="has-child" id="a-has-b"><sch:param name="parent" value="a"/><sch:param name="child" value="b"/></sch:pattern>
        <sch:pattern id="c-has-d"><sch:rule context="c">
          <sch:assert id="c-d" role="ignored-because-there-is-an-id" test="d">A c has a d, é.</sch:assert>
          <sch:assert role="shape" test="e">A c has an e.</sch:assert>
        </sch:rule></sch:pattern>
      </sch:schema>
      """;

  private static List<String> command(String program) {
    return new ArrayList<>(program.equals("java") ? List.of("java", "tools/Schematron.java") : List.of("python3", "-I", "tools/schematron_check.py"));
  }

  @BeforeEach
  void theProgramsNeedTheirInterpreters() { Tool.require(Tool.PYTHON); }

  private static Tool.Result run(String program, Path... arguments) {
    List<String> command = command(program);
    for (Path argument : arguments) command.add(argument.toString());
    return Tool.run(command);
  }

  private static Path write(Path dir, String name, String text) throws IOException { return Files.writeString(dir.resolve(name), text); }

  @ParameterizedTest
  @ValueSource(strings = {"java", "python"})
  void aDocumentThatSatisfiesTheRulesPassesAndTheStatusIs0(String program, @TempDir Path dir) throws IOException {
    Path rules = write(dir, "r.sch", RULES);
    Path good = write(dir, "good.xml", "<r><a><b/></a><c><d/><e/></c></r>");
    Tool.Result r = run(program, rules, good);
    assertEquals(0, r.exit(), r.output());
    assertTrue(r.output().lines().anyMatch(l -> l.equals(good + ": PASS")), r.output());
  }

  @ParameterizedTest
  @ValueSource(strings = {"java", "python"})
  void aDocumentThatBreaksTheRulesFailsWithTheIdOfEachFailedAssertInTheOrderTheyFiredAndTheStatusIs1(String program, @TempDir Path dir) throws IOException {
    Path rules = write(dir, "r.sch", RULES);
    Path good = write(dir, "good.xml", "<r><a><b/></a><c><d/><e/></c></r>");
    Path bad = write(dir, "bad.xml", "<r><a/><c/></r>");
    Tool.Result r = run(program, rules, good, bad);
    assertEquals(1, r.exit(), r.output());
    List<String> lines = r.output().lines().filter(l -> !l.startsWith("Picked up")).toList();
    assertEquals(good + ": PASS", lines.get(0));
    assertEquals(bad + ": FAIL (3 failed assert(s))", lines.get(1));
    assertTrue(lines.get(2).startsWith("  - [] A a has a b. (at "), "an assert of an abstract pattern has neither an id nor a role, and has the pattern's parameters put in: " + lines.get(2));
    assertTrue(lines.get(3).startsWith("  - [c-d] A c has a d, é. (at "), "the id, and the text as written: " + lines.get(3));
    assertTrue(lines.get(4).startsWith("  - [shape] A c has an e. (at /r/c)"), "the role where the assert has no id: " + lines.get(4));
    assertEquals(5, lines.size(), r.output());
  }

  @ParameterizedTest
  @ValueSource(strings = {"java", "python"})
  void aSchemaOrADocumentThatCannotBeReadIsStatus2(String program, @TempDir Path dir) throws IOException {
    Path rules = write(dir, "r.sch", RULES);
    assertEquals(2, run(program, dir.resolve("absent.sch"), write(dir, "good.xml", "<r/>")).exit(), "a schema that is not there");
    assertEquals(2, run(program, write(dir, "broken.sch", "<sch:schema"), write(dir, "good.xml", "<r/>")).exit(), "a schema that is not XML");
    assertEquals(2, run(program, rules, dir.resolve("absent.xml")).exit(), "a document that is not there");
    assertEquals(2, run(program, rules, write(dir, "broken.xml", "<r>")).exit(), "a document that is not XML");
    assertEquals(2, run(program, rules).exit(), "no document");
  }
}
