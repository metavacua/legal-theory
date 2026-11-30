package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.ls.DOMImplementationLS;
import org.w3c.dom.ls.LSOutput;

import io.github.metavacua.rule11.render.akn.AknDefects.Defect;

/**
 * The Schematron rules of {@code spec/rule11-akn.sch}, which say what the Akoma Ntoso schema cannot. A document that is right passes every rule. For each rule
 * there is a document that is made wrong in one way, as an edit of the DOM of a right one, and the test says which rules it breaks, exactly; and whether the
 * schema would have accepted it, which for most of the edits it would: those are the defects that only these rules find. The rules are run by the JDK's own
 * XSLT processor (see {@link AknSchematron}); {@link SchematronEnginesTest} shows that lxml, which is libxslt, gives the same verdicts.
 */
class AknSchematronTest {

  private static final String SCH = "http://purl.oclc.org/dsdl/schematron";

  private final AknSchematron schematron = new AknSchematron();
  // ------------------------------------------------------------------------------------------------ the documents that are right

  static Stream<String> right() throws IOException { return AknDefects.right().keySet().stream(); }

  @ParameterizedTest(name = "{0}")
  @MethodSource("right")
  void aDocumentThatIsRightPassesEveryRule(String name) throws IOException {
    assertEquals(List.of(), schematron.failures(AknDefects.right().get(name)));
  }

  // ------------------------------------------------------------------------------------------------ the documents that are made wrong


  static Stream<Defect> defects() { return AknDefects.defects(); }

  @ParameterizedTest(name = "{0}")
  @MethodSource("defects")
  void aDefectIsRejectedByTheRuleThatStatesIt(Defect defect) throws IOException {
    Document d = AknDefects.with(defect);
    Path file = writeForReading(defect, d);
    assertEquals(defect.failures(), new TreeSet<>(schematron.failures(file)), "the asserts that fail (the document is right before the edit: see the tests above)");
    assertEquals(defect.schemaAccepts(), AknXsd.errors(d).isEmpty(), "whether the Akoma Ntoso schema accepts the document: " + AknXsd.errors(d));
  }

  /** The document with the defect, and the asserts that it must fail, in {@code target/test-output/defects}, for a reader or another Schematron engine. Returns the file of the document. */
  private static Path writeForReading(Defect defect, Document d) throws IOException {
    Path dir = Path.of("target", "test-output", "defects");
    Files.createDirectories(dir);
    String slug = defect.name().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    DOMImplementationLS ls = (DOMImplementationLS) d.getImplementation().getFeature("LS", "3.0");
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    LSOutput out = ls.createLSOutput();
    out.setEncoding("UTF-8");
    out.setByteStream(bytes);
    ls.createLSSerializer().write(d, out);
    Path file = Files.write(dir.resolve(slug + ".akn.xml"), bytes.toByteArray());
    Files.writeString(dir.resolve(slug + ".fails"), String.join("\n", new TreeSet<>(defect.failures())) + "\n");
    return file;
  }

  @Test
  void everyRuleIsBrokenByADefectOfTheTable() throws Exception {
    Set<String> rules = new TreeSet<>();
    Document sch = AknSupport.parse(Files.readString(AknSchematron.RULES));
    var asserts = sch.getElementsByTagNameNS(SCH, "assert");
    for (int i = 0; i < asserts.getLength(); i++) rules.add(((Element) asserts.item(i)).getAttribute("id"));
    Set<String> broken = new TreeSet<>();
    defects().forEach(defect -> broken.addAll(defect.failures()));
    assertEquals(rules, broken, "a rule that no defect of the table breaks is a rule that no test would miss");
  }
}
