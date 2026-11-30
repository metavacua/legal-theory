package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Assumptions;

/**
 * The one way the tests run a program of the machine: {@code python3} for the scripts of {@code tools/}, {@code xmllint}, {@code bash} for the downloads of
 * jing and the Nu HTML Checker. A program's output goes to a temporary file, so that nothing waits for a pipe to close and the timeout is real: a program that
 * has not ended when it runs out is killed, with the programs it started, and the run is reported as timed out.
 *
 * <p>It also holds the one policy for a test whose program is not on the machine ({@link #require(Need)}): the test fails, naming the program and the way to
 * opt out; with {@code -Drule11.external=skip} it is skipped instead, and the number skipped is reported when the test run ends ({@link ToolReport}).
 */
public final class Tool {

  /** How a run ended: the exit status, everything that the program wrote (its two streams together), and whether it was stopped for running out of time. */
  public record Result(int exit, String output, boolean timedOut) {

    /** The last line that the program printed. */
    public String lastLine() {
      String[] lines = output.strip().split("\n");
      return lines[lines.length - 1];
    }
  }

  /** A program that a test needs: its name for a person, and a command that ends with status 0 where the program is there and works. */
  public record Need(String name, List<String> probe) { }

  /** {@code python3} with {@code lxml}, which the scripts of {@code tools/} need. */
  public static final Need PYTHON = new Need("python3 with lxml", List.of("python3", "-I", "-c", "import lxml.etree"));

  /** {@code xmllint}, from libxml2: the second build of the RELAX NG implementation that lxml holds, and the second implementation of XML Schema. */
  public static final Need XMLLINT = new Need("xmllint (libxml2)", List.of("xmllint", "--version"));

  /** The system property of the policy: {@code require} (the default) or {@code skip}. */
  static final String POLICY = "rule11.external";

  /** The time that a run is given if the caller names none. */
  static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(10);

  /** The exit status that a shell gives for a program that is not there; used when a program cannot be started at all. */
  static final int NOT_FOUND = 127;

  private static final Map<Need, String> PROBED = new ConcurrentHashMap<>();
  private static final Map<String, Integer> SKIPPED = new ConcurrentHashMap<>();

  private Tool() { }

  /** Runs the command in the project's directory, giving it {@link #DEFAULT_TIMEOUT}. */
  public static Result run(List<String> command) { return run(DEFAULT_TIMEOUT, command); }

  /** Runs {@code python3 -I} with the arguments (isolated mode: no environment variable, no user site and no current directory is put on the module path). */
  public static Result python(Object... arguments) {
    List<String> command = new ArrayList<>(List.of("python3", "-I"));
    for (Object argument : arguments) command.add(argument.toString());
    return run(command);
  }

  /**
   * Runs the command in the project's directory and waits for it at most as long as {@code timeout}. A program that is not there, or cannot be started, ends
   * with {@link #NOT_FOUND} and says why in its output. A program that has not ended in time is killed, together with every process it started, and the
   * result says that it timed out; what it wrote until then is in the output.
   */
  public static Result run(Duration timeout, List<String> command) {
    Path file;
    try {
      file = Files.createTempFile("rule11-tool-", ".out");
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    try {
      Process process = new ProcessBuilder(command).directory(Path.of("").toAbsolutePath().toFile()).redirectErrorStream(true).redirectOutput(file.toFile()).start();
      boolean ended = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
      if (!ended) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly().waitFor();
      }
      String output = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
      return ended ? new Result(process.exitValue(), output, false) : new Result(-1, output + "\n(stopped: it had not ended after " + timeout + ")", true);
    } catch (IOException e) {
      return new Result(NOT_FOUND, "cannot run " + command.get(0) + ": " + e.getMessage(), false);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted while " + command + " ran", e);
    } finally {
      try {
        Files.deleteIfExists(file);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
  }

  /**
   * Requires the program for the test that calls this. If the program is on the machine and works, nothing happens; if it is not, the policy of
   * {@link #missing(String, String)} applies.
   */
  public static void require(Need need) {
    String problem = PROBED.computeIfAbsent(need, n -> {
      Result r = run(Duration.ofMinutes(1), n.probe());
      return r.exit() == 0 ? "" : "`" + String.join(" ", n.probe()) + "` ended with status " + r.exit() + (r.output().isBlank() ? "" : ": " + r.output().strip());
    });
    if (!problem.isEmpty()) missing(need.name(), problem);
  }

  /**
   * The policy for a test that cannot make its check because a program is missing. The test FAILS, with a message that names the program, says why, and says how
   * to opt out: a check that is skipped when its program is missing is not a check, so skipping is not the default. With {@code -Drule11.external=skip} the test
   * is skipped instead and counted, and {@link ToolReport} prints the count to standard error when the test run ends.
   */
  public static void missing(String program, String why) {
    String message = program + " is not available on this machine (" + why + "). The tests that need it run the independent checks of the generated documents, "
        + "and a check that is skipped when its program is missing is not a check. Install it (README.md lists every prerequisite), or opt out knowingly with -D"
        + POLICY + "=skip, which skips the tests that need it and reports how many were skipped.";
    if (!"skip".equals(System.getProperty(POLICY, "require"))) fail(message);
    SKIPPED.merge(program, 1, Integer::sum);
    Assumptions.abort("SKIPPED, because -D" + POLICY + "=skip was given: " + message);
  }

  /** How many tests were skipped so far for want of each program, by the name of the program. The map is the live one, so that a test can take back its own entry. */
  static Map<String, Integer> skipped() { return SKIPPED; }

  /** The report that is printed when the run ends, if any test was skipped for want of a program: how many, for want of what, and that the checks were not made. */
  static String skippedReport() {
    Map<String, Integer> sorted = new TreeMap<>(SKIPPED);
    int total = sorted.values().stream().mapToInt(Integer::intValue).sum();
    String forWantOf = sorted.entrySet().stream().map(e -> e.getKey() + " (" + e.getValue() + ")").collect(Collectors.joining("; "));
    return "\n!!! -D" + POLICY + "=skip: " + total + " test(s) did NOT run, for want of " + forWantOf
        + ".\n!!! The checks that they stand for were not made. Install the programs (README.md lists them) and run without -D" + POLICY + "=skip.\n";
  }
}
