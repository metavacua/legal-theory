package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;

/**
 * The one runner of the tests' programs ({@link Tool}): that it reports how a program ended, that its timeout stops a program that does not end (which two
 * runners that read all output before they waited could not), and the policy for a program that is not on the machine.
 */
class ToolTest {

  private static final Tool.Need MISSING = new Tool.Need("a program that is not there (the test of Tool)", List.of("rule11-no-such-program"));

  // ------------------------------------------------------------------------------------------------ how a program ends

  @Test
  void theExitStatusAndBothStreamsOfAProgramThatEndsAreReported() {
    Tool.Result r = Tool.run(List.of("bash", "-c", "echo out; echo err >&2; exit 3"));
    assertEquals(3, r.exit());
    assertFalse(r.timedOut());
    assertTrue(r.output().contains("out") && r.output().contains("err"), r.output());
    assertEquals("err", r.lastLine(), "the last line is the last that was printed");
  }

  @Test
  void aProgramThatWritesMoreThanAPipeHoldsEndsAndAllOfItsOutputIsThere() {
    Tool.Result r = Tool.run(List.of("bash", "-c", "head -c 3000000 /dev/zero | tr '\\0' x"));
    assertEquals(0, r.exit());
    assertEquals(3_000_000, r.output().length());
  }

  @Test
  void aProgramThatIsNotThereEndsWithTheStatusOfAShellAndSaysWhy() {
    Tool.Result r = Tool.run(List.of("rule11-no-such-program", "--version"));
    assertEquals(Tool.NOT_FOUND, r.exit());
    assertFalse(r.timedOut());
    assertTrue(r.output().contains("rule11-no-such-program"), r.output());
  }

  @Test
  void pythonRunsInIsolatedMode() {
    Tool.require(Tool.PYTHON);
    assertEquals("1", Tool.python("-c", "import sys; print(sys.flags.isolated)").output().strip());
  }

  // ------------------------------------------------------------------------------------------------ the timeout

  @Test
  void aProgramThatDoesNotEndIsStoppedAtTheTimeoutAndReportedAsTimedOutWithinAFewSeconds() {
    long start = System.nanoTime();
    Tool.Result r = Tool.run(Duration.ofSeconds(1), List.of("sleep", "30"));
    double seconds = (System.nanoTime() - start) / 1e9;
    assertTrue(r.timedOut(), "a program that runs for thirty seconds, given one, has timed out");
    assertEquals(-1, r.exit());
    assertTrue(r.output().contains("stopped"), r.output());
    assertTrue(seconds < 10, "the run was stopped after " + seconds + " seconds, not after the thirty that the program wanted");
  }

  @Test
  void aProgramThatPrintsAndThenDoesNotEndKeepsWhatItPrinted() {
    Tool.Result r = Tool.run(Duration.ofSeconds(2), List.of("bash", "-c", "echo before; sleep 30"));
    assertTrue(r.timedOut());
    assertTrue(r.output().startsWith("before"), r.output());
  }

  @Test
  void aProgramThatKeepsItsOutputOpenInAProcessItStartedIsStoppedToo(@TempDir Path dir) throws Exception {
    // the shell ends at once only if it is killed; the process it started holds the output open, and would write the file a second later if it were not killed
    Path survivor = dir.resolve("survivor");
    Tool.Result r = Tool.run(Duration.ofMillis(300), List.of("bash", "-c", "(sleep 1; echo alive > '" + survivor + "') & wait"));
    assertTrue(r.timedOut());
    Thread.sleep(2000);
    assertFalse(Files.exists(survivor), "the process that the program started was left running after the run was stopped");
  }

  @Test
  void theOutputOfAProgramThatEndsInTimeIsNotMarkedAsStopped() {
    Tool.Result r = Tool.run(Duration.ofSeconds(20), List.of("bash", "-c", "echo done"));
    assertFalse(r.timedOut());
    assertEquals("done\n", r.output());
  }

  // ------------------------------------------------------------------------------------------------ the policy for a program that is not there

  /** Runs the body with the policy set to the value, and puts the property back. */
  private static void under(String policy, Runnable body) {
    String before = System.getProperty(Tool.POLICY);
    System.setProperty(Tool.POLICY, policy);
    try {
      body.run();
    } finally {
      if (before == null) System.clearProperty(Tool.POLICY);
      else System.setProperty(Tool.POLICY, before);
    }
  }

  @Test
  void aProgramThatIsThereIsRequiredWithoutAFuss() {
    under("require", () -> Tool.require(new Tool.Need("java", List.of("java", "-version"))));
  }

  @Test
  void aMissingProgramFailsTheTestAndTheMessageNamesTheProgramAndTheWayToOptOut() {
    under("require", () -> {
      AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> Tool.require(MISSING));
      assertTrue(error.getMessage().contains(MISSING.name()), error.getMessage());
      assertTrue(error.getMessage().contains("-Drule11.external=skip"), error.getMessage());
      assertTrue(error.getMessage().contains("rule11-no-such-program"), "it says what it tried: " + error.getMessage());
    });
  }

  @Test
  void anUnknownPolicyIsNotAnOptOut() {
    under("ignore", () -> assertThrows(AssertionFailedError.class, () -> Tool.require(MISSING)));
  }

  @Test
  void withTheOptOutAMissingProgramSkipsTheTestAndTheSkipsAreCountedAndReported() {
    under("skip", () -> {
      try {
        assertThrows(TestAbortedException.class, () -> Tool.require(MISSING));
        assertThrows(TestAbortedException.class, () -> Tool.require(MISSING));
        assertEquals(2, Tool.skipped().get(MISSING.name()));
        String report = Tool.skippedReport();
        assertTrue(report.contains("did NOT run") && report.contains(MISSING.name() + " (2)"), report);
        assertTrue(report.contains("run without -Drule11.external=skip"), report);
      } finally {
        Tool.skipped().remove(MISSING.name());
      }
    });
  }

  @Test
  void aProgramThatTheCallerFindsMissingFollowsTheSamePolicy() {
    under("require", () -> assertThrows(AssertionFailedError.class, () -> Tool.missing("jing", "it could not be fetched")));
    under("skip", () -> {
      try {
        assertThrows(TestAbortedException.class, () -> Tool.missing("jing (test of Tool)", "it could not be fetched"));
      } finally {
        Tool.skipped().remove("jing (test of Tool)");
      }
    });
  }
}
