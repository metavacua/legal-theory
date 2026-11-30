package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.w3c.dom.Document;

/**
 * The rules of {@code spec/rule11-akn.sch}, run by lxml's ISO Schematron in Python ({@code python3 -I}): the JDK has no Schematron, and the rules are not run
 * by a Java library (that is why the project has none). libxml2's {@code xmllint --schematron} cannot compile these rules (it does not know {@code let}, nor
 * an axis in a context), so lxml is the engine. The result of a run is the ids of the asserts that failed, in the order they fired, so that a test can say
 * which rule a document broke. The tests that use it need {@code python3} with lxml, and are skipped where it is not (see {@link Python#hasLxml()}).
 */
final class AknSchematron {

  /** The file of the rules, in the project's {@code spec} directory (the tests run with the project's directory as the working directory). */
  static final Path RULES = Path.of("spec", "rule11-akn.sch");

  /** The rules and the file are the arguments; what is printed is the ids of the failed asserts, on one line, separated by spaces. */
  private static final String SCRIPT = """
      import sys
      from lxml import etree, isoschematron
      schematron = isoschematron.Schematron(etree.parse(sys.argv[1]), store_report=True)
      schematron.validate(etree.parse(sys.argv[2]))
      print(" ".join(schematron.validation_report.xpath("//svrl:failed-assert/@id", namespaces={"svrl": "http://purl.oclc.org/dsdl/svrl"})))
      """;

  /** The ids of the asserts that the file fails; empty if the document satisfies every rule. */
  List<String> failures(Path file) {
    try {
      Python.Result result = Python.run("-c", SCRIPT, RULES.toString(), file.toString());
      assertEquals(0, result.exitStatus(), "lxml could not run " + RULES + " on " + file + ":\n" + result.output());
      String ids = result.output().strip();
      return ids.isEmpty() ? List.of() : Arrays.asList(ids.split(" "));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** The ids of the asserts that the document fails; empty if the document satisfies every rule. */
  List<String> failures(Document document) {
    try {
      Path file = Files.createTempFile("akn-schematron-", ".akn.xml");
      try {
        Files.writeString(file, AknSupport.xml(document), StandardCharsets.UTF_8);
        return failures(file);
      } finally {
        Files.deleteIfExists(file);
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
