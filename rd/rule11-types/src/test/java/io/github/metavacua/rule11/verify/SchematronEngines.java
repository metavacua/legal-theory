package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import javax.xml.transform.Templates;

/**
 * The two engines that run an ISO Schematron file, for the tests. ISO Schematron is a pipeline of XSLT 1.0 stylesheets (spec/iso-schematron), so an engine is an
 * XSLT 1.0 processor running that skeleton: the JDK's own XSLTC, in {@code tools/Schematron.java}, and libxslt, through lxml, in {@code tools/schematron_check.py}.
 * They are independent XSLT engines; they are not independent Schematron compilers, since both run the same stylesheets.
 *
 * <p>The tests that need the verdict of a document many times use the JDK's engine in this JVM: {@code tools/Schematron.java} is compiled into {@code target/}
 * (it is the very program that {@code run.sh} runs) and its two methods are called, with the compiled schema kept. The tests that compare the engines run both
 * programs as programs, on many documents at once, and compare what they print.
 */
public final class SchematronEngines {

  private static final Pattern ID = Pattern.compile("^\\[([^\\]]*)\\] ");
  private static final Map<Path, Templates> COMPILED = new ConcurrentHashMap<>();
  private static Method compile;
  private static Method failedAsserts;

  private SchematronEngines() { }

  /** The failed asserts of the document under the rules, as the programs print them ({@code [id] message (at location)}), by the JDK's engine, in this JVM. */
  public static synchronized List<String> failedOnJdk(Path rules, Path document) {
    try {
      if (compile == null) load();
      Templates validator = COMPILED.get(rules);
      if (validator == null) {
        validator = (Templates) compile.invoke(null, rules);
        COMPILED.put(rules, validator);
      }
      @SuppressWarnings("unchecked")
      List<String> failed = (List<String>) failedAsserts.invoke(null, validator, document);
      return failed;
    } catch (InvocationTargetException e) {
      throw new AssertionError("the JDK's Schematron engine cannot run " + rules + " on " + document + ": " + e.getCause(), e.getCause());
    } catch (ReflectiveOperationException | IOException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Compiles {@code tools/Schematron.java} into {@code target/tools-classes} with the JDK's own compiler and finds the two methods that the tests call. */
  private static void load() throws IOException, ReflectiveOperationException {
    Path classes = Files.createDirectories(Path.of("target", "tools-classes"));
    JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
    int status = javac.run(null, null, null, "-proc:none", "--release", "21", "-d", classes.toString(), Path.of("tools", "Schematron.java").toString());
    if (status != 0) fail("tools/Schematron.java does not compile");
    Class<?> program = new URLClassLoader(new URL[] {url(classes)}, SchematronEngines.class.getClassLoader()).loadClass("Schematron");
    compile = program.getDeclaredMethod("compile", Path.class);
    failedAsserts = program.getDeclaredMethod("failedAsserts", Templates.class, Path.class);
    compile.setAccessible(true);
    failedAsserts.setAccessible(true);
  }

  private static URL url(Path directory) throws MalformedURLException { return directory.toUri().toURL(); }

  /** What a Schematron program printed: its exit status, and the failed asserts of each document, which has an entry (empty if it passed) in the order given. */
  public record Verdicts(int exit, Map<String, List<String>> failed) { }

  /** Runs {@code tools/Schematron.java}, the JDK's engine, as a program, on the documents. */
  public static Verdicts programOnJdk(Path rules, List<Path> documents) { return program(List.of("java", "tools/Schematron.java"), rules, documents); }

  /** Runs {@code tools/schematron_check.py}, lxml's engine (libxslt), as a program, on the documents. */
  public static Verdicts programOnLxml(Path rules, List<Path> documents) { return program(List.of("python3", "-I", "tools/schematron_check.py"), rules, documents); }

  private static Verdicts program(List<String> command, Path rules, List<Path> documents) {
    List<String> all = new ArrayList<>(command);
    all.add(rules.toString());
    documents.forEach(d -> all.add(d.toString()));
    Tool.Result r = Tool.run(all);
    assertTrue(r.exit() == 0 || r.exit() == 1, String.join(" ", command) + " ended with status " + r.exit() + ", which says that it could not run the schema:\n" + r.output());
    return new Verdicts(r.exit(), parse(r.output()));
  }

  /** The output of a Schematron program: {@code path: PASS} or {@code path: FAIL (n failed assert(s))}, each followed by {@code "  - "} and a line for each failed assert. */
  static Map<String, List<String>> parse(String output) {
    Map<String, List<String>> failed = new LinkedHashMap<>();
    List<String> current = null;
    for (String line : output.lines().filter(l -> !l.startsWith("Picked up")).toList()) {
      if (line.startsWith("  - ")) {
        if (current == null) throw new AssertionError("a failed assert before any document: " + line);
        current.add(line.substring("  - ".length()));
      } else {
        int colon = line.lastIndexOf(": ");
        if (colon < 0 || !(line.endsWith(": PASS") || line.substring(colon).startsWith(": FAIL ("))) throw new AssertionError("a line that is not a verdict: " + line);
        current = new ArrayList<>();
        failed.put(line.substring(0, colon), current);
      }
    }
    return failed;
  }

  /** The id (or role) of each failed assert, in order. */
  public static List<String> ids(List<String> failed) {
    return failed.stream().map(line -> {
      Matcher m = ID.matcher(line);
      if (!m.find()) throw new AssertionError("a failed assert that does not begin with its id: " + line);
      return m.group(1);
    }).toList();
  }
}
