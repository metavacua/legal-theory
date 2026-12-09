package io.github.metavacua.rule11.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.compose.PaperRecipe;
import io.github.metavacua.rule11.compose.PaperRecipe.Field;
import io.github.metavacua.rule11.compose.Rule11Composer;

/**
 * The Markdown rendition. Its one rule that is not "the text of each sentence, on a line of its own" is that the means by which a figure is derived (a query) is code:
 * between backticks if it is one line, and a fenced block if it has several, whatever backticks the text itself has.
 */
class MarkdownRendererTest {

  private final Rule11Composer composer = new Rule11Composer();
  private final MarkdownRenderer markdown = new MarkdownRenderer();

  /** The Markdown of the recipe paper whose derivation of the evidence of its factual contention is this text. */
  private String markdownWithDerivation(String derivation) {
    return markdown.render(composer.compose(PaperRecipe.base().with(Field.EVIDENCE_DERIVATION, derivation).unsigned()));
  }

  @Test
  void aDerivationOfOneLineIsInlineCodeOnALineOfItsOwn() {
    String text = markdownWithDerivation("Query: SELECT 1 AS a_placeholder;");
    assertTrue(text.contains("\n\n`Query: SELECT 1 AS a_placeholder;`\n\n"), text);
    assertFalse(text.contains("```"), "one line is not a fenced block");
  }

  @Test
  void aDerivationOfSeveralLinesIsAFencedBlockHoldingTheLinesAsTheyAre() {
    String text = markdownWithDerivation("Queries:\nSELECT 1 AS a_placeholder;\nSELECT 2 AS another_placeholder;");
    assertTrue(text.contains("\n\n```\nQueries:\nSELECT 1 AS a_placeholder;\nSELECT 2 AS another_placeholder;\n```\n\n"), text);
  }

  @Test
  void theMarksAreLongerThanAnyRunOfBackticksInTheTextSoThatNothingInTheTextCanEndTheCode() {
    assertTrue(markdownWithDerivation("Query: SELECT 'a `b` c';").contains("\n\n``Query: SELECT 'a `b` c';``\n\n"));
    assertTrue(markdownWithDerivation("Query: SELECT 'a ``b`` c';").contains("\n\n```Query: SELECT 'a ``b`` c';```\n\n"));
    assertTrue(markdownWithDerivation("Queries:\nSELECT '```';\nSELECT 1;").contains("\n\n````\nQueries:\nSELECT '```';\nSELECT 1;\n````\n\n"));
    assertTrue(markdownWithDerivation("`quoted` first").contains("\n\n`` `quoted` first ``\n\n"), "a text that begins or ends with a backtick is set off by a space, as Markdown reads it");
  }

  @Test
  void aDerivationFollowsTheSupportAndPrecedesTheNextContentionAndNothingElseIsCode() {
    String text = markdownWithDerivation("Query: SELECT 1 AS a_placeholder;");
    List<String> lines = text.lines().toList();
    int support = indexOfLineStarting(lines, "Evidentiary support: ");
    assertEquals("", lines.get(support + 1));
    assertEquals("`Query: SELECT 1 AS a_placeholder;`", lines.get(support + 2));
    assertEquals(4, text.chars().filter(c -> c == '`').count(), "the derivation of the fact and the one of the denial are the only code of the paper, two marks each");
  }

  private static int indexOfLineStarting(List<String> lines, String start) {
    for (int i = 0; i < lines.size(); i++) if (lines.get(i).startsWith(start)) return i;
    throw new AssertionError("no line begins with '" + start + "'");
  }
}
