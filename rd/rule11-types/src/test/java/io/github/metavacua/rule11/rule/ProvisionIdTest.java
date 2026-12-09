package io.github.metavacua.rule11.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * {@link ProvisionId} against the outline file and the rule's text. The enum is what the code can name; the file is what the rule says. They must
 * agree row for row, and every phrase of the file must be in the rule, in order, as {@code tools/check_outline.py} checks.
 */
class ProvisionIdTest {

  private static final Outline OUTLINE = Outline.load();
  private static final RuleText RULE = RuleText.load();

  @Test
  void theEnumEqualsTheOutlineFileRowForRowInIdsDispositionsAndOrder() {
    List<String> fromFile = OUTLINE.rows().stream().map(r -> r.id() + " " + r.disposition()).toList();
    List<String> fromEnum = Arrays.stream(ProvisionId.values()).map(p -> p.id() + " " + p.disposition()).toList();
    assertEquals(fromFile, fromEnum);
  }

  @Test
  void theNameOfEachConstantIsItsIdInCapitals() {
    for (ProvisionId p : ProvisionId.values()) {
      assertEquals(p.id().toUpperCase(Locale.ROOT).replace('.', '_'), p.name(), "the constant of " + p.id());
    }
  }

  @Test
  void idsAreUniqueAndEachLooksUpToItsConstant() {
    Set<String> seen = new HashSet<>();
    for (ProvisionId p : ProvisionId.values()) {
      assertTrue(seen.add(p.id()), "two constants have the id " + p.id());
      assertSame(p, ProvisionId.of(p.id()));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "a.s9", "A.S1.SIGNED", "a.s2 ", "c.5.a", "nope"})
  void anIdThatTheOutlineDoesNotHaveIsRefused(String id) {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ProvisionId.of(id));
    assertTrue(e.getMessage().contains("outline"), "the message says what is missing: " + e.getMessage());
  }

  @Test
  void theOutlineUsesEveryDispositionAndTheCountsAreThoseTheDesignStates() {
    Map<Disposition, Long> counts = new EnumMap<>(Disposition.class);
    for (OutlineRow r : OUTLINE.rows()) counts.merge(r.disposition(), 1L, Long::sum);
    // DESIGN.md: "Eleven phrases of the outline are classed EXTERNAL_ACT". Reclassifying a row would change what the mapping report has to carry.
    assertEquals(Map.of(Disposition.CAPTION, 11L, Disposition.MODELLED, 27L, Disposition.EXTERNAL_ACT, 11L,
        Disposition.EVENT_RECORD, 3L, Disposition.CONTENT_REQUIREMENT, 2L, Disposition.SCOPE, 1L), counts);
  }

  @Test
  void everyPhraseOfTheOutlineIsVerbatimInTheTextOfTheRuleInOrder() {
    String rule = RULE.rule();
    List<String> problems = new ArrayList<>();
    int cursor = 0;
    for (OutlineRow row : OUTLINE.rows()) {
      String phrase = RuleText.normalise(row.phrase());
      int at = rule.indexOf(phrase, cursor);
      if (at < 0) {
        problems.add(row.id() + (rule.contains(phrase) ? " is in the rule but not after the previous phrase" : " is not in the rule") + ": " + row.phrase());
        continue;
      }
      cursor = at + phrase.length();
    }
    assertEquals(List.of(), problems);
  }

  @Test
  void nothingSubstantiveOfTheRuleIsLeftOutOfTheOutline() {
    String rule = RULE.rule();
    boolean[] covered = new boolean[rule.length()];
    int cursor = 0;
    for (OutlineRow row : OUTLINE.rows()) {
      String phrase = RuleText.normalise(row.phrase());
      int at = rule.indexOf(phrase, cursor);
      assertTrue(at >= 0, row.id() + " must be found in order (see the test above)");
      Arrays.fill(covered, at, at + phrase.length(), true);
      cursor = at + phrase.length();
    }
    StringBuilder residue = new StringBuilder();
    for (int k = 0; k < rule.length(); k++) residue.append(covered[k] ? '\u0000' : rule.charAt(k));
    // The tool's own reading of what is left: labels such as (a), (1), (A) removed, and punctuation trimmed from each end.
    List<String> left = Arrays.stream(residue.toString().split("\u0000", -1))
        .map(x -> trim(x.replaceAll("\\([a-z0-9]+\\)", ""), " .;:,-"))
        .filter(x -> !x.isEmpty())
        .collect(Collectors.toList());
    assertEquals(List.of("rule 11"), left, "only the words 'Rule 11' of the heading may be left out of the outline");
  }

  private static String trim(String s, String characters) {
    int from = 0;
    int to = s.length();
    while (from < to && characters.indexOf(s.charAt(from)) >= 0) from++;
    while (to > from && characters.indexOf(s.charAt(to - 1)) >= 0) to--;
    return s.substring(from, to);
  }
}
