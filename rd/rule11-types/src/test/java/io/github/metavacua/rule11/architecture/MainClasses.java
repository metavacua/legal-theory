package io.github.metavacua.rule11.architecture;

import java.util.Arrays;
import java.util.List;

import io.github.metavacua.rule11.compose.Rule11Composer;

/**
 * The main classes of the project, read once: the architecture rules are about the model and its adapters, not about their tests, so these are the class files
 * of the directory that {@link Rule11Composer} was loaded from, and no test class is among them.
 */
public final class MainClasses {

  /** The root package of the project. */
  public static final String ROOT = "io.github.metavacua.rule11";

  private static final Classes ALL = Classes.under(Classes.directoryOf(Rule11Composer.class), ROOT);

  private MainClasses() { }

  static Classes all() { return ALL; }

  /** The main classes whose package is one of the packages (named in full) or below one of them, in the order of the names of their files. */
  public static List<Class<?>> in(String... packages) {
    return ALL.all().stream().filter(c -> Arrays.stream(packages).anyMatch(p -> Dependencies.matches(p + "..", c.getPackageName()))).toList();
  }
}
