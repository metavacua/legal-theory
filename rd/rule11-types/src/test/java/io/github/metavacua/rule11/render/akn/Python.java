package io.github.metavacua.rule11.render.akn;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Runs a script of {@code tools/} with {@code python3 -I} (isolated mode: no environment variable, no user site and no current directory is put on the module path). */
final class Python {

  /** What a run printed (standard output and standard error together) and how it ended. */
  record Result(int exitStatus, String output) {
    /** The last line that the script printed. */
    String lastLine() {
      String[] lines = output.strip().split("\n");
      return lines[lines.length - 1];
    }
  }

  private Python() { }

  /** Whether {@code python3} runs and has lxml, which the scripts need. */
  static boolean hasLxml() {
    try {
      return run("-c", "import lxml.etree").exitStatus() == 0;
    } catch (IOException e) {
      return false;
    }
  }

  /** Runs {@code python3 -I} with the arguments; waits at most a minute. */
  static Result run(String... arguments) throws IOException {
    List<String> command = new ArrayList<>(List.of("python3", "-I"));
    command.addAll(List.of(arguments));
    Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
    try {
      String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      if (!process.waitFor(60, TimeUnit.SECONDS)) {
        process.destroyForcibly();
        throw new IllegalStateException("python3 did not finish in a minute: " + command);
      }
      return new Result(process.exitValue(), output);
    } catch (InterruptedException e) {
      process.destroyForcibly();
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted while python3 ran: " + command, e);
    }
  }

  /** Runs a script with the arguments. */
  static Result script(Path script, Object... arguments) throws IOException {
    String[] all = new String[arguments.length + 1];
    all[0] = script.toString();
    for (int i = 0; i < arguments.length; i++) all[i + 1] = arguments[i].toString();
    return run(all);
  }
}
