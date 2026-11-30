package io.github.metavacua.rule11.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A Java source file, for the checks that a compiled class cannot answer (is there a {@code default} branch in the text of a switch?). What such a
 * check looks at is {@link #code()}: the text with comments, string literals, text blocks and character literals blanked out, so that a Javadoc that says
 * "no {@code default ->}" or a message that contains the word is not mistaken for a branch.
 */
record JavaSource(Path path, String text) {

  JavaSource {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(text, "text");
  }

  /** The text with every comment and every literal replaced by white space of the same length; line breaks are kept, so offsets and line numbers do not move. */
  String code() {
    StringBuilder out = new StringBuilder(text.length());
    int i = 0;
    int n = text.length();
    while (i < n) {
      char c = text.charAt(i);
      if (c == '/' && i + 1 < n && text.charAt(i + 1) == '/') {
        while (i < n && text.charAt(i) != '\n') { out.append(' '); i++; }
      } else if (c == '/' && i + 1 < n && text.charAt(i + 1) == '*') {
        out.append("  ");
        i += 2;
        while (i < n && !(text.charAt(i) == '*' && i + 1 < n && text.charAt(i + 1) == '/')) { out.append(blank(text.charAt(i))); i++; }
        if (i < n) { out.append("  "); i += 2; }
      } else if (text.startsWith("\"\"\"", i)) {
        out.append("   ");
        i += 3;
        while (i < n && !text.startsWith("\"\"\"", i)) {
          if (text.charAt(i) == '\\' && i + 1 < n) { out.append(' '); i++; }
          out.append(blank(text.charAt(i)));
          i++;
        }
        if (i < n) { out.append("   "); i += 3; }
      } else if (c == '"' || c == '\'') {
        out.append(' ');
        i++;
        while (i < n && text.charAt(i) != c && text.charAt(i) != '\n') {
          if (text.charAt(i) == '\\' && i + 1 < n) { out.append(' '); i++; }
          out.append(blank(text.charAt(i)));
          i++;
        }
        if (i < n && text.charAt(i) == c) { out.append(' '); i++; }
      } else {
        out.append(c);
        i++;
      }
    }
    return out.toString();
  }

  private static char blank(char c) { return c == '\n' || c == '\r' ? c : ' '; }

  /** The lines, counted from 1, on which the pattern matches in the code. */
  List<Integer> linesMatching(Pattern pattern) {
    String code = code();
    List<Integer> lines = new ArrayList<>();
    Matcher m = pattern.matcher(code);
    while (m.find()) lines.add(1 + (int) code.substring(0, m.start()).chars().filter(ch -> ch == '\n').count());
    return lines;
  }

  /** The number of matches of the pattern in the code. */
  int count(Pattern pattern) { return linesMatching(pattern).size(); }

  /** The line of the text, counted from 1. */
  String line(int number) { return text.lines().skip(number - 1L).findFirst().orElse("").strip(); }

  /** Every {@code .java} file under the given packages (each a path such as {@code io/github/metavacua/rule11/domain}) of a source root, in the order of their paths. */
  static List<JavaSource> under(Path sourceRoot, List<String> packagePaths) {
    List<JavaSource> sources = new ArrayList<>();
    for (String packagePath : packagePaths) {
      Path dir = sourceRoot.resolve(packagePath);
      if (!Files.isDirectory(dir)) continue;
      try (Stream<Path> files = Files.walk(dir)) {
        for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
          sources.add(new JavaSource(sourceRoot.relativize(file), Files.readString(file, StandardCharsets.UTF_8)));
        }
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
    return sources;
  }
}
