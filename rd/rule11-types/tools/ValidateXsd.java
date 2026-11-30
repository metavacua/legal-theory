import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.*;
import org.xml.sax.*;
import java.io.File;
import java.util.*;

/** Usage: java ValidateXsd.java schema.xsd document.xml  -- reports every validation error (JDK built-in Xerces). */
public class ValidateXsd {
  public static void main(String[] a) throws Exception {
    SchemaFactory f = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
    Schema s = f.newSchema(new File(a[0]));
    Validator v = s.newValidator();
    final List<String> errs = new ArrayList<>();
    v.setErrorHandler(new ErrorHandler() {
      public void warning(SAXParseException e) { errs.add("WARN  " + e.getLineNumber() + ":" + e.getColumnNumber() + " " + e.getMessage()); }
      public void error(SAXParseException e) { errs.add("ERROR " + e.getLineNumber() + ":" + e.getColumnNumber() + " " + e.getMessage()); }
      public void fatalError(SAXParseException e) throws SAXException { errs.add("FATAL " + e.getLineNumber() + ":" + e.getColumnNumber() + " " + e.getMessage()); throw e; }
    });
    try { v.validate(new StreamSource(new File(a[1]))); } catch (SAXException e) { /* recorded */ }
    System.out.println(errs.isEmpty() ? "VALID" : errs.size() + " problem(s):");
    for (String e : errs) System.out.println("  " + e);
  }
}
