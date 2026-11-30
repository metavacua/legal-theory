package io.github.metavacua.rule11.verify;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Runs a program of the machine in the project's directory, and reports how it ended and what it printed. The tools of the verification are Python and xmllint. */
final class Tool {

  /** How a run ended: the exit status, and everything that the program wrote, its two streams together. */
  record Result(int exit, String output) { }

  private static final long MINUTES = 10;

  /** Runs the command and waits for it; a program that has not ended after ten minutes is stopped and reported as a failure to end. */
  Result run(List<String> command) throws IOException, InterruptedException {
    Process p = new ProcessBuilder(command).directory(Path.of("").toAbsolutePath().toFile()).redirectErrorStream(true).start();
    byte[] out = p.getInputStream().readAllBytes();
    if (!p.waitFor(MINUTES, TimeUnit.MINUTES)) {
      p.destroyForcibly();
      return new Result(-1, new String(out, StandardCharsets.UTF_8) + "\n(stopped after " + MINUTES + " minutes)");
    }
    return new Result(p.exitValue(), new String(out, StandardCharsets.UTF_8));
  }

  /** Whether the command runs and ends with status 0: whether python3, lxml and xmllint are there. */
  boolean works(String... command) {
    try {
      return run(List.of(command)).exit() == 0;
    } catch (IOException e) {
      return false;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return false;
    }
  }
}
