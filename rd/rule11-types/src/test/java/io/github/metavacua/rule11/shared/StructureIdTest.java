package io.github.metavacua.rule11.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The ids that the structure of a document gives its own nodes: the one list that the document, the composer and the model (and, in a CHECK that a test compares with it, the database) name them from. */
class StructureIdTest {

  @Test
  void theIdOfAConstantIsItsNameInLowerCaseAndEveryOneIsAnIdentifierAndNoTwoAreTheSame() {
    Set<String> seen = new HashSet<>();
    for (StructureId id : StructureId.values()) {
      assertEquals(id.name().toLowerCase(java.util.Locale.ROOT), id.value());
      assertEquals(id.value(), Checks.identifier(id.value(), "a structure id"));
      assertTrue(seen.add(id.value()), id.value() + " is the id of two constants");
    }
    assertEquals(20, seen.size(), "the identity and its paragraph, (a) and three paragraphs, (b) and the lead-in with two paragraphs, (b)(1) and its paragraph, (b)(2), (b)(3) with two subsections, "
        + "(b)(4) with two subsections and the paragraph of a statement that there are no denials");
  }

  @Test
  void theIdsAreTheOnesThatTheDocumentsAndTheFormatsHaveAlwaysUsed() {
    assertEquals(List.of("identity", "identity_1", "a", "a_unsigned", "a_signed", "a_verification", "b", "b_lead", "b_lead_1", "b_lead_2", "b_1", "b_1_1", "b_2", "b_3", "b_3_supported",
        "b_3_identified", "b_4", "b_4_warranted", "b_4_identified", "b_4_none"), Arrays.stream(StructureId.values()).map(StructureId::value).collect(Collectors.toList()),
        "the formats and their oracles name these ids (the Schematron, the checks in Python, the grammar): a change of one is a change of the format");
  }

  @Test
  void theParagraphOfASignerIsASignerAndItsNumberFromOne() {
    assertEquals("a_signer_1", StructureId.signer(1));
    assertEquals("a_signer_12", StructureId.signer(12));
    for (int bad : new int[] {0, -1}) assertThrows(IllegalArgumentException.class, () -> StructureId.signer(bad));
  }

  @ParameterizedTest
  @ValueSource(strings = {"identity", "identity_1", "a", "a_unsigned", "a_signed", "a_verification", "b", "b_lead", "b_lead_1", "b_lead_2", "b_1", "b_1_1", "b_2", "b_3", "b_3_supported",
      "b_3_identified", "b_4", "b_4_warranted", "b_4_identified", "b_4_none", "a_signer_0", "a_signer_1", "a_signer_9", "a_signer_10", "a_signer_123456789012"})
  void theStructureUsesTheConstantsAndTheParagraphOfEverySigner(String id) {
    assertTrue(StructureId.uses(id), id);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "A", "B_2", "Identity", "identity ", " a", "a_signer", "a_signer_", "a_signer_x", "a_signer_1x", "a_signer_1_1", "a_signer_-1", "xa_signer_1", "b_5", "b_3_other", "b_",
      "F1", "L1", "S1", "X1", "U1-L1", "rule11b2_para_1", "a.s1", "a-unsigned"})
  void anyOtherIdIsNotOneThatTheStructureUses(String id) {
    assertFalse(StructureId.uses(id), id);
  }

  @Test
  void theIdsThatTheStructureUsesAreRefusedANullAndTheNumberOfASignerIsNotAConstant() {
    assertThrows(NullPointerException.class, () -> StructureId.uses(null));
    assertTrue(Arrays.stream(StructureId.values()).noneMatch(id -> id.value().startsWith("a_signer_")));
  }
}
