package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.w3c.dom.Document;

import com.helger.schematron.SchematronException;
import com.helger.schematron.pure.SchematronResourcePureXPath;
import com.helger.schematron.svrl.SVRLHelper;
import com.helger.schematron.svrl.jaxb.SchematronOutputType;

/**
 * The rules of {@code spec/rule11-akn.sch}, run by ph-schematron-pure (a Schematron engine in Java that evaluates the rules' XPath itself). The result of a run
 * is the ids of the asserts that failed, in the order they fired, so that a test can say which rule a document broke.
 */
final class AknSchematron {

  /** The file of the rules, as a resource of the test classpath (the {@code spec} directory is a test resource directory of the build). */
  static final String RULES = "rule11-akn.sch";

  private final SchematronResourcePureXPath rules;

  AknSchematron() {
    rules = SchematronResourcePureXPath.builderFromClassPath(RULES).build();
    assertTrue(rules.isValidSchematron(), "spec/" + RULES + " is not a valid Schematron schema");
  }

  /** The ids of the asserts that the document fails; empty if the document satisfies every rule. */
  List<String> failures(Document document) {
    try {
      SchematronOutputType report = rules.applySchematronValidationToSVRL(document, null);
      return SVRLHelper.getAllFailedAssertions(report).stream().map(f -> f.getID()).toList();
    } catch (SchematronException e) {
      throw new IllegalStateException("the Schematron engine failed on the document: " + e.getMessage(), e);
    }
  }
}
