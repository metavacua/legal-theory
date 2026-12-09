package io.github.metavacua.rule11.persistence.sqlite;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the CHECK constraints out of the text of a {@code CREATE TABLE}, and out of the message SQLite gives when one fails, in the same form: the expression
 * between the parentheses, on one line. A suite can then say which CHECK constraints it has made fail, and which of them it has not.
 */
final class SchemaChecks {

  private static final Pattern CHECK = Pattern.compile("(?i)\\bCHECK\\s*\\(");
  private static final String FAILED = "CHECK constraint failed: ";

  private SchemaChecks() { }

  /** The expressions of the CHECK constraints in a {@code CREATE TABLE}, column constraints and table constraints alike. */
  static Set<String> declaredIn(String createTable) {
    String code = withoutComments(createTable);
    Set<String> expressions = new LinkedHashSet<>();
    Matcher check = CHECK.matcher(code);
    while (check.find()) {
      int start = check.end();
      int depth = 1;
      boolean quoted = false;
      int i = start;
      for (; i < code.length() && depth > 0; i++) {
        char c = code.charAt(i);
        if (c == '\'') quoted = !quoted;
        else if (!quoted && c == '(') depth++;
        else if (!quoted && c == ')') depth--;
      }
      if (depth != 0) throw new IllegalArgumentException("a CHECK whose parenthesis is not closed: " + code.substring(check.start()));
      expressions.add(oneLine(code.substring(start, i - 1)));
    }
    return expressions;
  }

  /** The expression of the CHECK constraint that a refusal reports, or nothing if the message is not that of a CHECK constraint. */
  static String failedIn(String sqliteMessage) {
    int at = sqliteMessage.indexOf("(" + FAILED);
    if (at < 0) return null;
    String rest = sqliteMessage.substring(at + 1 + FAILED.length());
    return oneLine(rest.endsWith(")") ? rest.substring(0, rest.length() - 1) : rest);
  }

  private static String oneLine(String expression) {
    return expression.replaceAll("\\s+", " ").trim();
  }

  private static String withoutComments(String sql) {
    StringBuilder out = new StringBuilder();
    boolean quoted = false;
    for (int i = 0; i < sql.length(); i++) {
      char c = sql.charAt(i);
      if (c == '\'') quoted = !quoted;
      if (!quoted && c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
        while (i < sql.length() && sql.charAt(i) != '\n') i++;
        out.append('\n');
        continue;
      }
      out.append(c);
    }
    return out.toString();
  }
}
