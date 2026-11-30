package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;

import org.w3c.dom.Document;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * The OASIS Akoma Ntoso 3.0 schema ({@code akomantoso30.xsd}, with the {@code xml.xsd} it imports), run by the JDK's own validator. The schema files are not
 * in the repository (they are the standard's, and {@code lib/} is not tracked): their location is the system property {@code rule11.akn.xsd}, and a test
 * that needs them FAILS, with the way to get them, if they are not there. A check that is skipped when its oracle is missing is not a check.
 */
final class AknXsd {

  static final String PROPERTY = "rule11.akn.xsd";
  static final String DEFAULT = "lib/akn/akomantoso30.xsd";
  private static final String SOURCE = "https://docs.oasis-open.org/legaldocml/akn-core/v1.0/os/part2-specs/schemas/";

  private static Schema schema;

  private AknXsd() { }

  /** The compiled schema; compiled once, by a new {@link SchemaFactory} that may read files and nothing else. */
  static synchronized Schema schema() {
    if (schema == null) schema = compile();
    return schema;
  }

  private static Schema compile() {
    return compile(Path.of(System.getProperty(PROPERTY, DEFAULT)));
  }

  /** Compiles the schema in the file; fails the test, with the way to get the schema, if the file or the {@code xml.xsd} beside it is missing. */
  static Schema compile(Path xsd) {
    Path imported = xsd.resolveSibling("xml.xsd");
    for (Path file : List.of(xsd, imported)) {
      if (!Files.isRegularFile(file)) {
        fail("The Akoma Ntoso 3.0 schema file " + file.toAbsolutePath() + " is missing. These tests validate against the OASIS schema and do not run without it. "
            + "Get it with: mkdir -p lib/akn && cd lib/akn && curl -O " + SOURCE + "akomantoso30.xsd -O " + SOURCE + "xml.xsd"
            + " (or set the system property " + PROPERTY + " to the location of akomantoso30.xsd, with xml.xsd beside it).");
      }
    }
    try {
      SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
      assertTrue(factory.getClass().getName().startsWith("com.sun.org.apache.xerces.internal."),
          "the schema is to be run by the JDK's own validator, not by another that the class path provides: " + factory.getClass().getName());
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "file");
      factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "file");
      return factory.newSchema(xsd.toFile());
    } catch (SAXException e) {
      throw new IllegalStateException("the schema " + xsd + " cannot be compiled: " + e.getMessage(), e);
    }
  }

  /** Every error and warning that the validator reports for the XML text; empty if the document is valid. */
  static List<String> errors(String xml) {
    return errors(new StreamSource(new StringReader(xml)));
  }

  /** Every error and warning that the validator reports for the DOM; empty if the document is valid. */
  static List<String> errors(Document document) {
    return errors(new DOMSource(document));
  }

  private static List<String> errors(Source source) {
    List<String> problems = new ArrayList<>();
    Validator validator = schema().newValidator();
    try {
      validator.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "file");
      validator.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "file");
      validator.setErrorHandler(new ErrorHandler() {
        @Override public void warning(SAXParseException e) { problems.add("warning at " + e.getLineNumber() + ":" + e.getColumnNumber() + ": " + e.getMessage()); }
        @Override public void error(SAXParseException e) { problems.add("error at " + e.getLineNumber() + ":" + e.getColumnNumber() + ": " + e.getMessage()); }
        @Override public void fatalError(SAXParseException e) throws SAXException { problems.add("fatal error at " + e.getLineNumber() + ":" + e.getColumnNumber() + ": " + e.getMessage()); throw e; }
      });
      validator.validate(source);
    } catch (SAXException e) {
      if (problems.isEmpty()) problems.add(e.getMessage());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return problems;
  }
}
