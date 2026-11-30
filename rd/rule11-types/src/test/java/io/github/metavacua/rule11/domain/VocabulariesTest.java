package io.github.metavacua.rule11.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.paper.Category;
import io.github.metavacua.rule11.document.representations.Mode;
import io.github.metavacua.rule11.document.signature.Capacity;
import io.github.metavacua.rule11.domain.certification.Attitude;
import io.github.metavacua.rule11.domain.certification.PresentingAct;
import io.github.metavacua.rule11.domain.factual.EvidenceKind;
import io.github.metavacua.rule11.domain.legal.ArgumentMode;
import io.github.metavacua.rule11.domain.legal.AuthorityKind;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.paper.LinkBasis;
import io.github.metavacua.rule11.domain.regime.ImproperPurposeScope;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.SourceStatus;
import io.github.metavacua.rule11.rule.Outline;
import io.github.metavacua.rule11.rule.ProvisionId;
import io.github.metavacua.rule11.rule.RuleText;

/**
 * The enumerations of the model against the sources they come from. The ones that the rule lists (the acts of presenting, the modes of an argument, the
 * attitudes, the kinds of contention and of paper) must be the rule's own list, word for word and in the rule's order. The ones the model adds (kinds of
 * authority, of evidence, of link) are not in the rule, and the SQL schema's CHECK lists must agree with every enumeration that is stored.
 */
class VocabulariesTest {

  private static final Outline OUTLINE = Outline.load();

  private static String phrase(ProvisionId id) { return RuleText.normaliseKeepingCase(OUTLINE.row(id).phrase()); }

  private static String words(Enum<?> constant) { return constant.name().toLowerCase(Locale.ROOT).replace('_', ' '); }

  /** Asserts that the words occur in the phrase, each after the one before. */
  private static void assertInOrder(String phrase, List<String> words) {
    int at = 0;
    for (String w : words) {
      int i = phrase.indexOf(w, at);
      assertTrue(i >= 0, "'" + w + "' does not follow the previous words in: " + phrase);
      at = i + w.length();
    }
  }

  @Test
  void theActsOfPresentingAreTheFourThatTheRuleListsInItsOrder() {
    assertEquals(List.of("signing", "filing", "submitting", "later advocating"), Arrays.stream(PresentingAct.values()).map(VocabulariesTest::words).toList());
    assertInOrder(phrase(ProvisionId.B_LEAD_ACTS), Arrays.stream(PresentingAct.values()).map(VocabulariesTest::words).toList());
  }

  @Test
  void theModesOfAnArgumentAreTheFourThatTheRuleListsInItsOrder() {
    List<String> inTheRule = List.of("extending", "modifying", "reversing", "establishing new law");
    assertEquals(4, ArgumentMode.values().length);
    assertEquals(List.of("extend", "modify", "reverse", "establish new law"), Arrays.stream(ArgumentMode.values()).map(VocabulariesTest::words).toList());
    assertInOrder(phrase(ProvisionId.B_2_MODES), inTheRule);
    // The document's modes carry the rule's words, in the same order, one for each mode of the domain.
    assertEquals(inTheRule, Arrays.stream(Mode.values()).map(m -> m.words().fragment()).toList());
    assertEquals(List.of(RuleWords.EXTENDING, RuleWords.MODIFYING, RuleWords.REVERSING, RuleWords.ESTABLISHING_NEW_LAW), Arrays.stream(Mode.values()).map(Mode::words).toList());
  }

  @Test
  void theAttitudesOfTheStandardAreKnowledgeInformationAndBeliefAsTheRuleSaysAndAllIsAllOfThem() {
    assertEquals(List.of("knowledge", "information", "belief"), Arrays.stream(Attitude.values()).map(VocabulariesTest::words).toList());
    assertInOrder(phrase(ProvisionId.B_LEAD_STANDARD), Arrays.stream(Attitude.values()).map(VocabulariesTest::words).toList());
    assertEquals(EnumSet.allOf(Attitude.class), Attitude.ALL);
  }

  @Test
  void theKindsOfLegalContentionAreTheClaimsDefensesAndOthersOfTheRule() {
    assertEquals(List.of("claim", "defense", "other"), Arrays.stream(ContentionKind.values()).map(VocabulariesTest::words).toList());
    assertInOrder(phrase(ProvisionId.B_2_CONTENTIONS), List.of("claims", "defenses", "other legal contentions"));
  }

  @Test
  void theCategoriesOfPaperAreTheThreeThatRule11aGovernsAndTheFiveThatRule11dExcludes() {
    assertEquals(List.of("pleading", "written motion", "other paper", "disclosure", "discovery request", "discovery response", "discovery objection", "discovery motion"),
        Arrays.stream(PaperCategory.values()).map(VocabulariesTest::words).toList());
    assertInOrder(phrase(ProvisionId.A_S1_PAPER), List.of("pleading", "written motion", "other paper"));
    assertInOrder(phrase(ProvisionId.D_S1), List.of("disclosures", "discovery requests", "responses", "objections", "motions"));
    assertEquals(EnumSet.of(PaperCategory.DISCLOSURE, PaperCategory.DISCOVERY_REQUEST, PaperCategory.DISCOVERY_RESPONSE, PaperCategory.DISCOVERY_OBJECTION, PaperCategory.DISCOVERY_MOTION),
        PaperCategory.DISCOVERY);
  }

  @Test
  void theDocumentsCategoriesAreTheGovernedOnesInTheRulesWords() {
    assertEquals(List.of(RuleWords.PLEADING, RuleWords.WRITTEN_MOTION, RuleWords.OTHER_PAPER), Arrays.stream(Category.values()).map(Category::words).toList());
    assertEquals(List.of("PLEADING", "WRITTEN_MOTION", "OTHER_PAPER"), Arrays.stream(Category.values()).map(Enum::name).toList());
    assertEquals(Arrays.stream(Category.values()).map(Enum::name).toList(), Arrays.stream(PaperCategory.values()).limit(3).map(Enum::name).toList());
  }

  @Test
  void theCapacitiesOfASignerAreTheTwoThatRule11aNames() {
    assertEquals(List.of(RuleWords.ATTORNEY_OF_RECORD, RuleWords.UNREPRESENTED_PARTY), Arrays.stream(Capacity.values()).map(Capacity::words).toList());
    assertInOrder(phrase(ProvisionId.A_S1_SIGNED), List.of("attorney of record"));
    assertInOrder(phrase(ProvisionId.B_LEAD_CERTIFIER), List.of("unrepresented party"));
  }

  @Test
  void theScopeOfTheImproperPurposeTestIsAnyOrPrimarily() {
    assertEquals(List.of("ANY", "PRIMARILY"), Arrays.stream(ImproperPurposeScope.values()).map(Enum::name).toList());
    assertEquals(List.of("PRIMARY_TEXT", "SECONDARY_ONLY"), Arrays.stream(SourceStatus.values()).map(Enum::name).toList());
  }

  // ------------------------------------------------------------------------------------------------ the SQL schema

  /** The names listed in {@code CHECK (column IN ('A', 'B', ...))} of a column of a table of sql/schema.sql. */
  private static List<String> checkListOf(String table, String column) {
    String schema = schema();
    Matcher t = Pattern.compile("CREATE TABLE " + table + "\\s*\\((.*?)\\n\\);", Pattern.DOTALL).matcher(schema);
    assertTrue(t.find(), "the schema has no table " + table);
    Matcher c = Pattern.compile("\\b" + column + "\\s+TEXT[^,]*?CHECK\\s*\\(\\s*" + column + "\\s+IN\\s*\\(([^)]*)\\)", Pattern.DOTALL).matcher(t.group(1));
    assertTrue(c.find(), "the table " + table + " has no CHECK (" + column + " IN (...))");
    return Arrays.stream(c.group(1).split(",")).map(s -> s.strip().replace("'", "")).toList();
  }

  private static String schema() {
    try (InputStream in = VocabulariesTest.class.getResourceAsStream("/schema.sql")) {
      if (in == null) throw new IllegalStateException("the test classpath has no /schema.sql (the pom puts sql/ on it)");
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  private static List<String> names(Enum<?>[] constants) { return Arrays.stream(constants).map(Enum::name).collect(Collectors.toList()); }

  @Test
  void everyStoredEnumerationAgreesWithTheCheckListOfItsColumnInTheSchema() {
    assertEquals(names(ImproperPurposeScope.values()), checkListOf("regime", "improper_purpose_scope"));
    assertEquals(names(SourceStatus.values()), checkListOf("regime", "source_status"));
    assertEquals(names(PaperCategory.values()), checkListOf("paper", "category"));
    assertEquals(names(Capacity.values()), checkListOf("signer", "kind"));
    assertEquals(names(AuthorityKind.values()), checkListOf("authority", "kind"));
    assertEquals(names(EvidenceKind.values()), checkListOf("evidence", "kind"));
    assertEquals(names(ContentionKind.values()), checkListOf("legal_contention", "kind"));
    assertEquals(names(ArgumentMode.values()), checkListOf("warrant", "mode"));
    assertEquals(names(LinkBasis.values()), checkListOf("supports_edge", "basis"));
  }

  @Test
  void theStatesOfAPaperAndOfItsVerificationInTheSchemaAreTheAlternativesOfTheTypes() {
    assertEquals(List.of("UNSIGNED", "SIGNED"), checkListOf("paper", "state"));
    assertEquals(List.of("NOT_REQUIRED", "VERIFIED"), checkListOf("paper", "verification"));
  }
}
