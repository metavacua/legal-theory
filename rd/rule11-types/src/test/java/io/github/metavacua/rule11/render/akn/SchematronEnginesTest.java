package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.render.akn.AknDefects.Defect;
import io.github.metavacua.rule11.verify.ControlDocuments;
import io.github.metavacua.rule11.verify.SchematronEngines;
import io.github.metavacua.rule11.verify.SchematronEngines.Verdicts;
import io.github.metavacua.rule11.verify.Tool;

/**
 * The two engines that run the project's Schematron files give the same verdict. ISO Schematron is a pipeline of XSLT 1.0 stylesheets, and the project runs
 * them on two XSLT processors that share no code: the JDK's XSLTC ({@code tools/Schematron.java}) and libxslt, through lxml ({@code tools/schematron_check.py}).
 * Both run the same skeleton, so what is independent is the engine, not the Schematron compiler. For the XHTML rules the documents are the six controls and the
 * mutants that the mutation harness writes (each declared mutation and each valid change on every control that it applies to, and one in eight of the generic mutants; an experiment that is not part of
 * the build ran the two on all of them, and they agreed); for the Akoma Ntoso rules, the documents that are right and every defect of the table. The two programs are
 * run as programs, once for each file of rules, and what they print must be the same, line for line: the ids of the failed asserts, their messages, and where in
 * the document they failed, in the order they fired. (The two did not agree at first: see {@code tools/rule11-xhtml.sch} on the nearest ancestor.)
 */
class SchematronEnginesTest {

  @BeforeEach
  void lxmlIsTheOtherEngine() { Tool.require(Tool.PYTHON); }

  /** Runs both programs on the documents and asserts that every document has the same failed asserts under both. Returns the verdicts of the JDK's. */
  private static Map<String, List<String>> bothAgree(Path rules, List<Path> documents) {
    Verdicts jdk = SchematronEngines.programOnJdk(rules, documents);
    Verdicts lxml = SchematronEngines.programOnLxml(rules, documents);
    assertEquals(documents.stream().map(Path::toString).toList(), new ArrayList<>(jdk.failed().keySet()), "the JDK's engine gives a verdict on each document");
    assertEquals(new ArrayList<>(lxml.failed().keySet()), new ArrayList<>(jdk.failed().keySet()), "lxml gives a verdict on the same documents");
    for (Path document : documents) {
      assertEquals(lxml.failed().get(document.toString()), jdk.failed().get(document.toString()), "the failed asserts of " + document + ", by lxml and by the JDK");
    }
    assertEquals(lxml.exit(), jdk.exit(), "the exit status");
    return jdk.failed();
  }

  private static List<Path> xhtmlIn(Path directory) throws IOException {
    try (Stream<Path> files = Files.list(directory)) {
      return files.filter(f -> f.toString().endsWith(".xhtml")).sorted().toList();
    }
  }

  @Test
  void theTwoEnginesAgreeOnTheXhtmlControlsAndOnTheMutantsThatTheHarnessWrites(@TempDir Path dir) throws IOException {
    Path controls = dir.resolve("controls");
    new ControlDocuments().write(controls);
    Path mutants = dir.resolve("mutants");
    Tool.Result written = Tool.python(Path.of("tools", "mutate.py"), "--write-mutants", mutants, "--controls", controls, "--all-controls", "--seed", "7");
    assertEquals(0, written.exit(), written.output());
    List<Path> controlDocuments = xhtmlIn(controls);
    List<Path> documents = new ArrayList<>(controlDocuments);
    documents.addAll(xhtmlIn(mutants));
    assertTrue(documents.size() > 250, "the harness wrote " + (documents.size() - controlDocuments.size()) + " mutants");

    Map<String, List<String>> verdicts = bothAgree(Path.of("tools", "rule11-xhtml.sch"), documents);

    for (Path control : controlDocuments) assertEquals(List.of(), verdicts.get(control.toString()), control + " is a control, which every rule accepts");
    long rejected = verdicts.values().stream().filter(failed -> !failed.isEmpty()).count();
    assertTrue(rejected > 200, "the engines are compared on documents that fail, not only on documents that pass: " + rejected + " of " + documents.size() + " fail");
    TreeSet<String> ids = new TreeSet<>();
    verdicts.values().forEach(failed -> ids.addAll(SchematronEngines.ids(failed)));
    assertTrue(ids.size() > 25, "and on many different rules: " + ids);
  }

  @Test
  void theTwoEnginesAgreeOnTheAknDocumentsThatAreRightAndOnEveryDefectSeededIntoThem(@TempDir Path dir) throws IOException {
    List<Path> right = new ArrayList<>();
    for (Map.Entry<String, org.w3c.dom.Document> e : AknDefects.right().entrySet()) {
      right.add(Files.writeString(dir.resolve("right-" + right.size() + ".akn.xml"), AknSupport.xml(e.getValue()), StandardCharsets.UTF_8));
    }
    List<Path> defective = new ArrayList<>();
    for (Defect defect : (Iterable<Defect>) AknDefects.defects()::iterator) {
      defective.add(Files.writeString(dir.resolve("defect-" + defective.size() + ".akn.xml"), AknSupport.xml(AknDefects.with(defect)), StandardCharsets.UTF_8));
    }
    List<Path> documents = new ArrayList<>(right);
    documents.addAll(defective);

    Map<String, List<String>> verdicts = bothAgree(AknSchematron.RULES, documents);

    for (Path document : right) assertEquals(List.of(), verdicts.get(document.toString()), document + " is right, so every rule accepts it");
    for (Path document : defective) assertTrue(!verdicts.get(document.toString()).isEmpty(), document + " has a defect, which a rule finds");
    TreeSet<String> ids = new TreeSet<>();
    verdicts.values().forEach(failed -> ids.addAll(SchematronEngines.ids(failed)));
    assertEquals(new TreeSet<>(AknDefects.defects().flatMap(d -> d.failures().stream()).toList()), ids, "the ids that the engines report are those that the table of defects declares");
  }
}
