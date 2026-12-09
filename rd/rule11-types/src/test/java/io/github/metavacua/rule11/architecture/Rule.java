package io.github.metavacua.rule11.architecture;

import java.util.List;
import java.util.function.Function;

/** A rule of the architecture: what it says, and, for a set of classes, the classes that break it (each message names one). */
record Rule(String description, Function<Classes, List<String>> violations) {

  /** Fails, with the messages of the classes that break the rule, if any does. */
  void check(Classes classes) {
    List<String> broken = violations.apply(classes);
    if (!broken.isEmpty()) throw new AssertionError("Rule '" + description + "' was violated (" + broken.size() + " times):\n" + String.join("\n", broken));
  }
}
