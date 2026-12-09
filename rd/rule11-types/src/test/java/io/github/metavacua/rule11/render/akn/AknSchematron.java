package io.github.metavacua.rule11.render.akn;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.w3c.dom.Document;

import io.github.metavacua.rule11.verify.SchematronEngines;

/**
 * The rules of {@code spec/rule11-akn.sch}, run on the JDK: ISO Schematron is a pipeline of XSLT 1.0 stylesheets (the reference implementation, in
 * {@code spec/iso-schematron}) and the JDK has an XSLT 1.0 processor, so {@code tools/Schematron.java} runs it with nothing else (see
 * {@link SchematronEngines}). The result of a run is the ids of the asserts that failed, in the order they fired, so that a test can say which rule a document
 * broke. {@link SchematronEnginesTest} shows that lxml's engine, libxslt, gives the same verdicts. (libxml2's own {@code xmllint --schematron} cannot compile
 * these rules: it does not know {@code let}, nor an axis in a context.)
 */
final class AknSchematron {

  /** The file of the rules, in the project's {@code spec} directory (the tests run with the project's directory as the working directory). */
  static final Path RULES = Path.of("spec", "rule11-akn.sch");

  /** The ids of the asserts that the file fails; empty if the document satisfies every rule. */
  List<String> failures(Path file) {
    return SchematronEngines.ids(SchematronEngines.failedOnJdk(RULES, file));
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
