package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * The form of the Schematron that states what a paper must be ({@code tools/rule11-xhtml.sch}), read as a document by the JDK's own DOM and XPath: what a reader of its findings
 * relies on, and what the reports of the two engines are keyed by. Every assertion has an id, which is its name in a report, and a role, which is the kind of finding; and the message
 * of every assertion begins by citing the provision of Rule 11 that a document violates, in the form {@code Rule 11(b)(2) [b.2.existing]:}, where the id is one that
 * {@code spec/rule11-outline.tsv} has and the citation is the one that the id gives. The file holds no copy of the text of the rule: what needs the text is read from the rule by
 * {@code tools/structure_check.py}. The rule is applied to a file that breaks it, too, so that a rule that finds nothing is not mistaken for a file that is right.
 */
class XhtmlSchematronTest {

  private static final String SCHEMATRON = "http://purl.oclc.org/dsdl/schematron";
  private static final Path RULES = Path.of("tools", "rule11-xhtml.sch");
  private static final Path OUTLINE = Path.of("spec", "rule11-outline.tsv");
  private static final Pattern CITATION = Pattern.compile("^(Rule 11(?:\\([a-z0-9]+\\))*) \\[([a-z0-9._]+)\\]: ");

  private static Document parse(byte[] schema) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    return factory.newDocumentBuilder().parse(new ByteArrayInputStream(schema));
  }

  private static List<Element> assertions(Document schema) throws Exception {
    var xpath = XPathFactory.newInstance().newXPath();
    xpath.setNamespaceContext(new NamespaceContext() {
      @Override public String getNamespaceURI(String prefix) { return "sch".equals(prefix) ? SCHEMATRON : XMLConstants.NULL_NS_URI; }
      @Override public String getPrefix(String namespaceUri) { throw new UnsupportedOperationException(); }
      @Override public Iterator<String> getPrefixes(String namespaceUri) { throw new UnsupportedOperationException(); }
    });
    NodeList found = (NodeList) xpath.evaluate("//sch:assert", schema, XPathConstants.NODESET);
    List<Element> out = new ArrayList<>();
    for (int i = 0; i < found.getLength(); i++) out.add((Element) found.item(i));
    return out;
  }

  /** The ids of the provisions of the outline: the first column of the file, after its header row. */
  private static Set<String> outlineIds() throws IOException {
    Set<String> ids = new HashSet<>();
    for (String line : Files.readAllLines(OUTLINE).stream().skip(1).filter(l -> !l.isBlank()).toList()) ids.add(line.substring(0, line.indexOf('\t')));
    return ids;
  }

  /** The subdivision of Rule 11 that an id of the outline names: {@code b.2.existing} is in {@code Rule 11(b)(2)}, and the title ({@code t.}) is in {@code Rule 11} itself. */
  static String citationOf(String id) {
    String[] parts = id.split("\\.");
    if (parts[0].equals("t")) return "Rule 11";
    boolean numbered = parts.length > 1 && parts[1].matches("[0-9]");
    if (parts[0].equals("b") && numbered && "1234".contains(parts[1])) return "Rule 11(b)(" + parts[1] + ")";
    if (parts[0].equals("c") && numbered) return "Rule 11(c)(" + parts[1] + ")";
    return "Rule 11(" + parts[0] + ")";
  }

  /** What is wrong with the assertions of a Schematron file: no id, no role, an id used twice, a message that does not cite a provision of the outline, or cites another subdivision than its id gives. */
  private static List<String> problems(Document schema, Set<String> outline) throws Exception {
    List<String> problems = new ArrayList<>();
    Set<String> ids = new HashSet<>();
    for (Element assertion : assertions(schema)) {
      String id = assertion.getAttribute("id"), message = assertion.getTextContent().strip();
      if (id.isEmpty()) problems.add("no id: " + message);
      else if (!ids.add(id)) problems.add("the id " + id + " is used twice");
      if (assertion.getAttribute("role").isEmpty()) problems.add("no role: " + id);
      Matcher m = CITATION.matcher(message);
      if (!m.find()) problems.add("no citation of a provision: " + id);
      else if (!outline.contains(m.group(2))) problems.add(id + " cites " + m.group(2) + ", which the outline does not have");
      else if (!citationOf(m.group(2)).equals(m.group(1))) problems.add(id + " cites " + m.group(1) + ", and " + m.group(2) + " is in " + citationOf(m.group(2)));
    }
    return problems;
  }

  @Test
  void theCitationThatAnIdGivesIsTheSubdivisionThatItNames() {
    assertEquals("Rule 11", citationOf("t.title"));
    assertEquals("Rule 11(a)", citationOf("a.s1.signed"));
    assertEquals("Rule 11(b)", citationOf("b.lead.presenting"));
    assertEquals("Rule 11(b)(2)", citationOf("b.2.existing"));
    assertEquals("Rule 11(c)(5)", citationOf("c.5.s1"));
    assertEquals("Rule 11(d)", citationOf("d.s1"));
  }

  @Test
  void everyAssertionOfTheRulesOfThePaperHasAnIdAndARoleAndCitesAProvisionOfTheRuleThatItsIdNamesInTheOutline() throws Exception {
    Document schema = parse(Files.readAllBytes(RULES));
    assertTrue(assertions(schema).size() > 100, "the file asserts what XPath 1.0 can say of a paper: " + assertions(schema).size());
    assertEquals(List.of(), problems(schema, outlineIds()));
  }

  @Test
  void aFileWhoseAssertionsHaveNoIdOrRoleOrCitationOrACitationThatDoesNotFitIsRefused() throws Exception {
    String bad = """
        <sch:schema xmlns:sch="http://purl.oclc.org/dsdl/schematron">
          <sch:pattern><sch:rule context="a">
            <sch:assert role="r" test="b">Rule 11(a) [a.s2]: no id</sch:assert>
            <sch:assert id="no-role" test="b">Rule 11(a) [a.s2]: no role</sch:assert>
            <sch:assert id="twice" role="r" test="b">Rule 11(a) [a.s2]: the first</sch:assert>
            <sch:assert id="twice" role="r" test="b">Rule 11(a) [a.s2]: the second</sch:assert>
            <sch:assert id="no-citation" role="r" test="b">a message that does not cite a provision</sch:assert>
            <sch:assert id="unknown" role="r" test="b">Rule 11(a) [a.s99]: a provision that the outline does not have</sch:assert>
            <sch:assert id="wrong-subdivision" role="r" test="b">Rule 11(b)(2) [a.s2]: a citation that is not the id's</sch:assert>
            <sch:assert id="fine" role="r" test="b">Rule 11(a) [a.s2]: nothing wrong</sch:assert>
          </sch:rule></sch:pattern>
        </sch:schema>
        """;
    assertEquals(List.of(
        "no id: Rule 11(a) [a.s2]: no id",
        "no role: no-role",
        "the id twice is used twice",
        "no citation of a provision: no-citation",
        "unknown cites a.s99, which the outline does not have",
        "wrong-subdivision cites Rule 11(b)(2), and a.s2 is in Rule 11(a)"), problems(parse(bad.getBytes(StandardCharsets.UTF_8)), outlineIds()));
  }
}
