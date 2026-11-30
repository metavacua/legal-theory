package io.github.metavacua.rule11.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.metavacua.rule11.rule.Disposition;
import io.github.metavacua.rule11.rule.Outline;
import io.github.metavacua.rule11.rule.OutlineRow;
import io.github.metavacua.rule11.rule.RuleText;
import io.github.metavacua.rule11.shared.XmlChars;

/**
 * {@link RuleWords} is the only way a document can speak in the rule's own words. Each constant must be a verbatim fragment, whole words, of the phrase
 * of the provision it names in {@code spec/rule11-outline.tsv}, and of the rule's text in {@code sources/frcp11.txt}, after the normalisation that
 * {@code tools/check_outline.py} applies (white space, quotes, dashes); the case of the first letter does not matter, because a fragment that starts a
 * sentence in the rule starts with a capital there and one that does not, does not.
 */
class RuleWordsTest {

  private static final Outline OUTLINE = Outline.load();
  private static final RuleText RULE = RuleText.load();

  @ParameterizedTest
  @EnumSource(RuleWords.class)
  void theFragmentIsVerbatimInThePhraseOfItsProvision(RuleWords words) {
    OutlineRow row = OUTLINE.row(words.provision());
    String phrase = RuleText.normaliseKeepingCase(row.phrase());
    String fragment = RuleText.normaliseKeepingCase(words.fragment());
    assertTrue(RuleText.containsAsWords(phrase, fragment),
        () -> words + ": '" + fragment + "' is not, word for word, in the phrase of " + row.id() + ": '" + phrase + "'");
  }

  @ParameterizedTest
  @EnumSource(RuleWords.class)
  void theFragmentIsVerbatimInTheTextOfTheRule(RuleWords words) {
    String rule = RULE.ruleKeepingCase();
    String fragment = RuleText.normaliseKeepingCase(words.fragment());
    assertTrue(RuleText.containsAsWords(rule, fragment), () -> words + ": '" + fragment + "' is not, word for word, in the text of the rule");
  }

  @ParameterizedTest
  @EnumSource(RuleWords.class)
  void theFragmentIsAlreadyInTheNormalFormItIsComparedIn(RuleWords words) {
    String fragment = words.fragment();
    assertEquals(RuleText.normaliseKeepingCase(fragment), fragment, "no stray white space, typographic quote or dash, in " + words);
    assertEquals(fragment, XmlChars.requireLegal(fragment));
  }

  @ParameterizedTest
  @EnumSource(RuleWords.class)
  void capitalisedChangesTheFirstLetterAndNothingElse(RuleWords words) {
    String fragment = words.fragment();
    String capitalised = words.capitalised();
    assertEquals(fragment.length(), capitalised.length());
    assertEquals(Character.toUpperCase(fragment.charAt(0)), capitalised.charAt(0));
    assertEquals(fragment.substring(1), capitalised.substring(1));
  }

  @ParameterizedTest
  @EnumSource(RuleWords.class)
  void noConstantQuotesWhatTheRuleSaysOfAnActOfTheCourtOrAParty(RuleWords words) {
    // A document says what a paper holds. What a court or a movant must or may do is not modelled, so it is not quoted either.
    assertNotEquals(Disposition.EXTERNAL_ACT, OUTLINE.row(words.provision()).disposition(), words + " quotes " + words.provision().id());
  }

  @Test
  void theFragmentsAreDistinct() {
    Set<String> seen = new HashSet<>();
    for (RuleWords w : RuleWords.values()) assertTrue(seen.add(w.fragment().toLowerCase(java.util.Locale.ROOT)), "two constants quote '" + w.fragment() + "'");
  }

  @Test
  void aCaptionIsQuotedWithItsFinalFullStopLeftOut() {
    // The captions that headings use: "Signature." and "Representations to the Court." are quoted as the words of the caption.
    assertEquals("Signature", RuleWords.SIGNATURE.fragment());
    assertEquals("Representations to the Court", RuleWords.REPRESENTATIONS_TO_THE_COURT.fragment());
  }
}
