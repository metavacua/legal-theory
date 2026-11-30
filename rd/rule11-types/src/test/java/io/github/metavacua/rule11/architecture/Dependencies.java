package io.github.metavacua.rule11.architecture;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;

/**
 * Which classes each class depends on, as the JDK's own {@code jdeps} reads it from the bytecode: every class that a class file names, in a field, a signature,
 * a supertype, an annotation, a throws clause or the code itself (a call, a {@code new}, a cast, a catch, a class literal, a pattern). jdeps is the tool that
 * {@link ToolProvider} gives to a program; what it prints is text, and reading that text is all the custom code here. A class that is named only as the
 * value of an annotation's element ({@code @A(Foo.class)}) is the one kind of reference that jdeps does not report.
 */
final class Dependencies {

  /** A line of {@code jdeps -verbose:class}: {@code "   from.Class   -> to.Class   where"}; the lines that name an archive or a module are not indented. */
  private static final Pattern EDGE = Pattern.compile("^\\s+(\\S+)\\s+->\\s+(\\S+)\\s.*$");

  private Dependencies() { }

  /**
   * Runs jdeps over the class files in the directory, which is also its class path, and reads the classes that the analysed classes depend on, which are
   * those whose names the pattern matches, and, with them, the classes in the same package and the JDK's.
   */
  static Map<String, Set<String>> read(Path classes, String includePattern) {
    ToolProvider jdeps = ToolProvider.findFirst("jdeps").orElseThrow(() -> new IllegalStateException("the tests need a JDK: there is no jdeps tool"));
    StringWriter out = new StringWriter();
    StringWriter err = new StringWriter();
    int status = jdeps.run(new PrintWriter(out), new PrintWriter(err), "-verbose:class", "-filter:none", "-q", "-include", includePattern, "-cp", classes.toString(), classes.toString());
    if (status != 0) throw new IllegalStateException("jdeps ended with status " + status + ":\n" + err + out);
    return parse(out.toString());
  }

  /** The edges that jdeps printed, from the name of a class to the names of the classes that it depends on. */
  static Map<String, Set<String>> parse(String output) {
    Map<String, Set<String>> dependencies = new TreeMap<>();
    for (String line : output.split("\n")) {
      Matcher edge = EDGE.matcher(line);
      if (edge.matches()) dependencies.computeIfAbsent(edge.group(1), from -> new TreeSet<>()).add(edge.group(2));
    }
    return dependencies;
  }

  /** The package of a class, from its binary name: {@code a.b.C$D} is in {@code a.b}. */
  static String packageOf(String className) {
    int dot = className.lastIndexOf('.');
    return dot < 0 ? "" : className.substring(0, dot);
  }

  /** Whether the package is one that the pattern names: {@code a.b..} is {@code a.b} and every package below it, {@code a.b} is that package only. */
  static boolean matches(String pattern, String packageName) {
    return pattern.endsWith("..") ? packageName.equals(pattern.substring(0, pattern.length() - 2)) || packageName.startsWith(pattern.substring(0, pattern.length() - 1)) : packageName.equals(pattern);
  }
}
