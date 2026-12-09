package io.github.metavacua.rule11.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The classes that the architecture rules are about: every class file under a root package of a directory, loaded without being initialised (what a rule
 * about the shape of a class asks {@link Class}), and, for each, the classes it depends on, which jdeps reads from the bytecode ({@link Dependencies}). There
 * are no tests among them: a directory of the project's classes holds the main classes, and a directory of the test classes holds, under a root of its own,
 * the deliberately bad samples.
 */
final class Classes {

  private final List<Class<?>> classes;
  private final Map<String, Set<String>> dependencies;

  private Classes(List<Class<?>> classes, Map<String, Set<String>> dependencies) {
    this.classes = List.copyOf(classes);
    this.dependencies = Map.copyOf(dependencies);
  }

  /** The directory of class files that the class was loaded from: {@code target/classes} for a main class, {@code target/test-classes} for a test class. */
  static Path directoryOf(Class<?> marker) {
    try {
      Path location = Path.of(marker.getProtectionDomain().getCodeSource().getLocation().toURI());
      if (!Files.isDirectory(location)) throw new IllegalStateException(marker.getName() + " was not loaded from a directory of class files but from " + location);
      return location;
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  /** The classes in the directory whose package is the root or below it, with their dependencies. */
  static Classes under(Path directory, String root) {
    List<Class<?>> loaded;
    try (Stream<Path> files = Files.walk(directory.resolve(root.replace('.', '/')))) {
      loaded = files.filter(f -> f.toString().endsWith(".class")).sorted().<Class<?>>map(f -> load(directory.relativize(f))).toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return new Classes(loaded, Dependencies.read(directory, Pattern.quote(root) + "\\..*"));
  }

  private static Class<?> load(Path classFile) {
    String file = classFile.toString().replace('\\', '/');
    String name = file.substring(0, file.length() - ".class".length()).replace('/', '.');
    try {
      return Class.forName(name, false, Classes.class.getClassLoader());
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException("the class file " + file + " does not load as " + name, e);
    }
  }

  /** Every class, in the order of the names of their files. */
  List<Class<?>> all() { return classes; }

  /** The names of the classes that the class depends on, those in its own package and the JDK's included. */
  Set<String> dependenciesOf(Class<?> type) { return dependencies.getOrDefault(type.getName(), Set.of()); }
}
