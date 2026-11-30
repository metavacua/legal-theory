package io.github.metavacua.rule11.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/** The reader of source text behind the source scans: it must see a branch in code and must not see one in a comment or a literal. */
class JavaSourceTest {

  static final Pattern DEFAULT_BRANCH = Pattern.compile("\\bdefault\\b\\s*(->|:)");

  private static JavaSource source(String text) { return new JavaSource(Path.of("T.java"), text); }

  @Test
  void aDefaultArrowInASwitchIsFoundWithItsLine() {
    JavaSource s = source("""
        class T {
          int f(int x) {
            return switch (x) {
              case 1 -> 1;
              default -> 0;
            };
          }
        }
        """);
    assertEquals(List.of(5), s.linesMatching(DEFAULT_BRANCH));
  }

  @Test
  void aDefaultColonLabelAndACaseNullDefaultAreFound() {
    JavaSource s = source("""
        class T {
          void f(Object o, int x) {
            switch (x) {
              case 1: break;
              default:
                break;
            }
            switch (o) {
              case null, default -> { }
            }
          }
        }
        """);
    assertEquals(List.of(5, 9), s.linesMatching(DEFAULT_BRANCH));
  }

  @Test
  void aDefaultMethodOfAnInterfaceAndTheDefaultOfAnAnnotationAreNotBranches() {
    JavaSource s = source("""
        interface T {
          default int f() { return 1; }
          @interface A { int value() default 1; }
        }
        """);
    assertEquals(List.of(), s.linesMatching(DEFAULT_BRANCH));
  }

  @Test
  void aCommentAJavadocAStringAndATextBlockAreNotCode() {
    JavaSource s = source("""
        /** Every switch is exhaustive and has no default -> branch. */
        class T {
          // default -> is what we do not write
          /* default: neither */
          String a = "default -> in a string";
          String b = "an escaped \\" quote and default -> still inside";
          char c = '"';
          String d = \"\"\"
              default -> inside a text block
              \"\"\";
        }
        """);
    assertEquals(List.of(), s.linesMatching(DEFAULT_BRANCH), s.code());
  }

  @Test
  void codeAfterALiteralOrACommentIsStillCode() {
    JavaSource s = source("""
        class T {
          int f(int x) {
            String a = "x"; /* c */ return switch (x) { default -> 1; };
          }
        }
        """);
    assertEquals(List.of(3), s.linesMatching(DEFAULT_BRANCH));
  }

  @Test
  void theNullLiteralIsFoundInCodeAndNotInACommentOrAString() {
    Pattern nul = Pattern.compile("\\bnull\\b");
    JavaSource s = source("""
        class T {
          // null is forbidden
          String a = "null";
          Object b = null;
        }
        """);
    assertEquals(List.of(4), s.linesMatching(nul));
    assertFalse(s.code().contains("forbidden"));
  }

  @Test
  void blankingKeepsEveryOffsetAndEveryLineBreak() {
    String text = "class T { // note\n  String s = \"a\\\"b\"; /* c\n d */ int x; }\n";
    JavaSource s = source(text);
    assertEquals(text.length(), s.code().length());
    for (int i = 0; i < text.length(); i++) {
      if (text.charAt(i) == '\n') assertEquals('\n', s.code().charAt(i), "the line break at " + i);
    }
    assertEquals("int x;", s.code().substring(s.code().indexOf("int"), s.code().indexOf("int") + 6));
  }

  @Test
  void theLineOfAMatchIsReadableFromTheText() {
    JavaSource s = source("class T {\n  Object b = null;\n}\n");
    assertEquals("Object b = null;", s.line(2));
  }
}
