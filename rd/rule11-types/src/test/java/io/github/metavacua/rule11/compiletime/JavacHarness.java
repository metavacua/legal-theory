package io.github.metavacua.rule11.compiletime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import com.sun.source.util.JavacTask;

import io.github.metavacua.rule11.compose.Rule11Composer;

/**
 * Compiles one source file, held in memory, against the main classes of the project, and reports what javac says about it: the key of each diagnostic
 * (such as {@code compiler.err.cant.apply.symbol}, which does not change with the wording of the message or the locale) and its line. It compiles with
 * the flags of the project's own build ({@code -Xlint:all}, release 21), and it only analyses: no class file is written, which is why a case takes some
 * tens of milliseconds.
 *
 * <p>This is how the tests show that something "must not compile". A shell loop that only checks that javac fails would also pass on a typo; here the
 * test names the diagnostic and the line, so only the intended violation passes, and each such case has a twin that compiles.
 */
public final class JavacHarness {

  /** One diagnostic of javac. */
  public record Finding(Diagnostic.Kind kind, String key, long line, String message) {

    public Finding {
      Objects.requireNonNull(kind, "kind");
      Objects.requireNonNull(key, "key");
      Objects.requireNonNull(message, "message");
    }

    @Override
    public String toString() {
      String first = message.lines().findFirst().orElse("");
      return kind + " " + key + " at line " + line + ": " + first;
    }
  }

  private static final List<String> OPTIONS = List.of("-proc:none", "--release", "21", "-Xlint:all");

  private final JavaCompiler compiler;
  private final String classpath;

  /** A harness whose sources see the classes in this directory (or jar), and the JDK. */
  public JavacHarness(Path classes) {
    this.compiler = Objects.requireNonNull(ToolProvider.getSystemJavaCompiler(), "the tests need a JDK: there is no system Java compiler");
    if (!Files.exists(classes)) throw new IllegalArgumentException("no such class path entry: " + classes);
    this.classpath = classes.toString();
  }

  /** A harness whose sources see the main classes of this project: the place the model's classes were loaded from. */
  public static JavacHarness overMainClasses() {
    try {
      return new JavacHarness(Path.of(Rule11Composer.class.getProtectionDomain().getCodeSource().getLocation().toURI()));
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Every diagnostic that javac reports for {@code source}, a compilation unit whose public top-level type, if any, is {@code className}. */
  public List<Finding> analyse(String className, String source) {
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    try (StandardJavaFileManager files = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
      List<String> options = new ArrayList<>(OPTIONS);
      options.add("-classpath");
      options.add(classpath);
      JavacTask task = (JavacTask) compiler.getTask(null, files, diagnostics, options, null, List.of(new Snippet(className, source)));
      task.parse();
      task.analyze();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return diagnostics.getDiagnostics().stream()
        .map(d -> new Finding(d.getKind(), d.getCode(), d.getLineNumber(), d.getMessage(Locale.ROOT)))
        .toList();
  }

  /** Asserts that javac has nothing to say about the source: no error, and no warning either, because the project's build turns warnings into errors. */
  public void assertCompiles(String className, String source) {
    List<Finding> findings = analyse(className, source);
    if (!findings.isEmpty()) fail(className + " must compile without any diagnostic, but javac reported:\n" + describe(findings));
  }

  /**
   * Asserts that javac refuses the source for one reason only: exactly one diagnostic, an error, with this key, at this line (counted from 1, in the
   * text as given, comments included).
   */
  public void assertRefused(String className, String source, String key, long line) {
    List<Finding> findings = analyse(className, source);
    if (findings.size() != 1) {
      fail(className + " must have exactly one violation, " + key + " at line " + line + ", but javac reported " + findings.size() + " diagnostics:\n" + describe(findings));
    }
    Finding only = findings.get(0);
    assertEquals(Diagnostic.Kind.ERROR, only.kind(), className + ": " + only);
    assertEquals(key, only.key(), className + ": the key of the diagnostic: " + only);
    assertEquals(line, only.line(), className + ": the line of the diagnostic " + key + ": " + only);
  }

  private static String describe(List<Finding> findings) {
    return findings.stream().map(f -> "  " + f).collect(Collectors.joining("\n"));
  }

  /** A source file that exists only in memory. */
  private static final class Snippet extends SimpleJavaFileObject {

    private final String source;

    Snippet(String className, String source) {
      super(URI.create("string:///" + className.replace('.', '/') + Kind.SOURCE.extension), Kind.SOURCE);
      this.source = Objects.requireNonNull(source, "source");
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) { return source; }
  }
}
