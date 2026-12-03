import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.xml.transform.Source;
import javax.xml.transform.Templates;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMResult;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Usage: java tools/Schematron.java rules.sch document.xml...
 *
 * Applies an ISO Schematron (ISO/IEC 19757-3) file to documents with the JDK's own XSLT 1.0 processor (XSLTC, javax.xml.transform), and nothing else.
 * ISO Schematron is defined as a pipeline of XSLT 1.0 stylesheets, which are the reference implementation and are used here as data
 * (spec/iso-schematron, unchanged, from lxml): include, expand the abstract patterns, compile the schema to a stylesheet that writes SVRL, run that on the document.
 * The stylesheets are looked for in spec/iso-schematron of the working directory, or in the directory that the system property schematron.stylesheets names.
 *
 * Prints, for each document, "path: PASS" or "path: FAIL (n failed assert(s))" and then a line for each failed assert, in the order that they fired:
 * "  - [id] message (at location)", where id is the id of the assert, or its role if it has none, or nothing. tools/schematron_check.py prints the same, from lxml's engine.
 * Exit status: 0 if every document passes, 1 if one fails, 2 if the schema cannot be compiled or a document cannot be read.
 */
public class Schematron {

  private static final String SVRL = "http://purl.oclc.org/dsdl/svrl";
  private static final List<String> PIPELINE = List.of("iso_dsdl_include.xsl", "iso_abstract_expand.xsl", "iso_svrl_for_xslt1.xsl");

  public static void main(String[] args) {
    System.exit(run(args, new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8)));
  }

  /** The program, with its output given: tests run it in this JVM. Returns the exit status. */
  public static int run(String[] args, PrintStream out) {
    if (args.length < 2) {
      System.err.println("Usage: java tools/Schematron.java rules.sch document.xml...");
      return 2;
    }
    try {
      Templates validator = compile(Path.of(args[0]));
      int failing = 0;
      for (int i = 1; i < args.length; i++) {
        List<String> failed = failedAsserts(validator, Path.of(args[i]));
        out.println(args[i] + ": " + (failed.isEmpty() ? "PASS" : "FAIL (" + failed.size() + " failed assert(s))"));
        for (String line : failed) out.println("  - " + line);
        if (!failed.isEmpty()) failing++;
      }
      return failing == 0 ? 0 : 1;
    } catch (Exception e) {
      System.err.println("cannot run the Schematron: " + e);
      return 2;
    }
  }

  /** The ISO pipeline applied to the schema: include, expand, compile to SVRL-writing XSLT, and compile that. */
  static Templates compile(Path schema) throws Exception {
    Path stylesheets = Path.of(System.getProperty("schematron.stylesheets", "spec/iso-schematron"));
    TransformerFactory factory = TransformerFactory.newDefaultInstance();
    Source stage = new StreamSource(schema.toFile());
    for (String name : PIPELINE) {
      DOMResult result = new DOMResult();
      factory.newTransformer(new StreamSource(stylesheets.resolve(name).toFile())).transform(stage, result);
      stage = new DOMSource(result.getNode());
    }
    return factory.newTemplates(stage);
  }

  /** The failed asserts of the document, each as "[id] message (at location)". */
  static List<String> failedAsserts(Templates validator, Path document) throws Exception {
    DOMResult svrl = new DOMResult();
    validator.newTransformer().transform(new StreamSource(document.toFile()), svrl);
    NodeList failed = ((Document) svrl.getNode()).getElementsByTagNameNS(SVRL, "failed-assert");
    List<String> lines = new ArrayList<>();
    for (int i = 0; i < failed.getLength(); i++) {
      Element assertion = (Element) failed.item(i);
      String id = assertion.hasAttribute("id") ? assertion.getAttribute("id") : assertion.getAttribute("role");
      String text = String.join(" ", assertion.getTextContent().trim().split("\\s+"));
      lines.add("[" + id + "] " + text + " (at " + assertion.getAttribute("location") + ")");
    }
    return lines;
  }
}
