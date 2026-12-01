import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.*;
import org.xml.sax.*;
import java.io.File;
import java.util.*;

/**
 * Usage: java ValidateXsd.java schema.xsd document.xml...
 *
 * The documents against the schema, by the JDK's own validator (its built-in Xerces). For each document it prints "path: VALID", or "path: n problem(s):" and each
 * error, warning and fatal error on a line of its own. The exit status is 0 if every document is valid, 1 if one is not, 2 if it is not given a schema and a document.
 */
public class ValidateXsd {
  public static void main(String[] a) throws Exception {
    if (a.length < 2) {
      System.err.println("Usage: java ValidateXsd.java schema.xsd document.xml...");
      System.exit(2);
    }
    SchemaFactory f = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
    Schema s = f.newSchema(new File(a[0]));
    int invalid = 0;
    for (int i = 1; i < a.length; i++) {
      Validator v = s.newValidator();
      final List<String> errs = new ArrayList<>();
      v.setErrorHandler(new ErrorHandler() {
        public void warning(SAXParseException e) { errs.add("WARN  " + e.getLineNumber() + ":" + e.getColumnNumber() + " " + e.getMessage()); }
        public void error(SAXParseException e) { errs.add("ERROR " + e.getLineNumber() + ":" + e.getColumnNumber() + " " + e.getMessage()); }
        public void fatalError(SAXParseException e) throws SAXException { errs.add("FATAL " + e.getLineNumber() + ":" + e.getColumnNumber() + " " + e.getMessage()); throw e; }
      });
      try { v.validate(new StreamSource(new File(a[i]))); } catch (SAXException e) { /* recorded */ }
      System.out.println(a[i] + ": " + (errs.isEmpty() ? "VALID" : errs.size() + " problem(s):"));
      for (String e : errs) System.out.println("  " + e);
      if (!errs.isEmpty()) invalid++;
    }
    System.exit(invalid == 0 ? 0 : 1);
  }
}
