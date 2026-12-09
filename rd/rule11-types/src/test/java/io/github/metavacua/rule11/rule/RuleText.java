package io.github.metavacua.rule11.rule;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The text of Rule 11 as {@code sources/frcp11.txt} holds it, and the normalisation that {@code tools/check_outline.py} applies before it compares
 * a phrase with the rule: Unicode compatibility normalisation, typographic quotes and dashes made plain, white space collapsed, and the case folded.
 * The normalisation is the same here, so that the Java tests and the Python tool agree on what "verbatim" means.
 */
public record RuleText(String raw) {

  private static final String RESOURCE = "/frcp11.txt";
  private static final Pattern WHITE_SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
  private static final String[][] PLAIN = {
      {"‘", "'"}, {"’", "'"}, {"“", "\""}, {"”", "\""}, {"–", "-"}, {"—", "-"}, {"−", "-"}, {" ", " "}};

  public RuleText {
    Objects.requireNonNull(raw, "raw");
  }

  /** Reads the rule's text from the test classpath. */
  public static RuleText load() {
    try (InputStream in = RuleText.class.getResourceAsStream(RESOURCE)) {
      if (in == null) throw new IllegalStateException("the test classpath has no " + RESOURCE + " (the pom puts sources/ on it)");
      return new RuleText(new String(in.readAllBytes(), StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** As {@code norm()} of {@code check_outline.py} does, except that the case is kept: compatibility normalisation, plain quotes and dashes, one space for any white space. */
  public static String normaliseKeepingCase(String s) {
    String t = Normalizer.normalize(s, Normalizer.Form.NFKC);
    for (String[] p : PLAIN) t = t.replace(p[0], p[1]);
    return WHITE_SPACE.matcher(t).replaceAll(" ").strip();
  }

  /** Exactly {@code norm()} of {@code check_outline.py}: the same, and lower case. */
  public static String normalise(String s) { return normaliseKeepingCase(s).toLowerCase(Locale.ROOT); }

  /**
   * The rule itself, normalised, as {@code check_outline.py} takes it: the non-blank lines before a line that is just "Notes" (or all of them), joined by
   * a space. Case is kept; apply {@link #normalise(String)} to get the tool's lower-cased text.
   */
  public String ruleKeepingCase() {
    List<String> lines = raw.lines().toList();
    int end = lines.size();
    for (int i = 0; i < lines.size(); i++) {
      if (lines.get(i).strip().equals("Notes")) { end = i; break; }
    }
    return normaliseKeepingCase(String.join(" ", lines.subList(0, end).stream().filter(l -> !l.isBlank()).toList()));
  }

  /** The rule, normalised exactly as the tool does it, in lower case. */
  public String rule() { return ruleKeepingCase().toLowerCase(Locale.ROOT); }

  /**
   * Whether {@code fragment} occurs in {@code text} as whole words, treating a capital or a small letter at the start of the fragment alike (a sentence
   * starts with a capital that the same words in the middle of a sentence do not have). Both arguments should be normalised already. Every other letter
   * must agree in case, so this is stricter than the tool's comparison, which folds all case.
   */
  public static boolean containsAsWords(String text, String fragment) {
    if (fragment.isEmpty()) return false;
    String flipped = Character.isUpperCase(fragment.charAt(0))
        ? Character.toLowerCase(fragment.charAt(0)) + fragment.substring(1)
        : Character.toUpperCase(fragment.charAt(0)) + fragment.substring(1);
    return occursAsWords(text, fragment) || occursAsWords(text, flipped);
  }

  private static boolean occursAsWords(String text, String fragment) {
    int from = 0;
    while (true) {
      int i = text.indexOf(fragment, from);
      if (i < 0) return false;
      boolean startsWord = i == 0 || !Character.isLetterOrDigit(text.charAt(i - 1));
      int end = i + fragment.length();
      boolean endsWord = end == text.length() || !Character.isLetterOrDigit(text.charAt(end));
      if (startsWord && endsWord) return true;
      from = i + 1;
    }
  }
}
