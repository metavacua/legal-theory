package io.github.metavacua.rule11.domain.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Rule 11(a): "The court must strike an unsigned paper unless the omission is promptly corrected after being called to the attorney's or party's
 * attention." Striking is the court's act, and is not modelled; the model records the two dates of the correction, and refuses a correction that is dated
 * before the omission was called to attention. And the other events: a withdrawal or a correction of a challenged unit under Rule 11(c)(2).
 */
class SignatureCorrectionTest {

  @Test
  void aCorrectionOnTheDayItWasCalledToAttentionOrAfterIsRecorded() {
    LocalDate called = LocalDate.of(2000, 1, 10);
    assertEquals(called, new SignatureCorrection(called, called).corrected());
    SignatureCorrection later = new SignatureCorrection(called, LocalDate.of(2000, 1, 11));
    assertEquals(called, later.calledToAttention());
    assertEquals(LocalDate.of(2000, 1, 11), later.corrected());
    assertEquals(new SignatureCorrection(called, called), new SignatureCorrection(called, called));
  }

  @Test
  void aCorrectionBeforeTheOmissionWasCalledToAttentionIsRefused() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new SignatureCorrection(LocalDate.of(2000, 1, 10), LocalDate.of(2000, 1, 9)));
    assertTrue(e.getMessage().contains("before"), e.getMessage());
    assertThrows(IllegalArgumentException.class, () -> new SignatureCorrection(LocalDate.of(2000, 3, 1), LocalDate.of(2000, 2, 29)));
    assertThrows(IllegalArgumentException.class, () -> new SignatureCorrection(LocalDate.of(2001, 1, 1), LocalDate.of(2000, 12, 31)));
  }

  @Test
  void bothDatesAreRequired() {
    assertThrows(NullPointerException.class, () -> new SignatureCorrection(null, LocalDate.of(2000, 1, 1)));
    assertThrows(NullPointerException.class, () -> new SignatureCorrection(LocalDate.of(2000, 1, 1), null));
  }

  @Test
  void aChallengedUnitIsAPaperAClaimOrDefenseAFactualContentionOrADenialEachNamedByItsId() {
    ChallengedUnit[] units = {
        new ChallengedUnit.OfPaper(new PaperId("P1")), new ChallengedUnit.OfLegalContention(new ContentionId("L1")),
        new ChallengedUnit.OfFactualContention(new FactId("F1")), new ChallengedUnit.OfDenial(new DenialId("D1"))};
    StringBuilder seen = new StringBuilder();
    for (ChallengedUnit unit : units) {
      seen.append(switch (unit) {
        case ChallengedUnit.OfPaper p -> "paper " + p.id() + ";";
        case ChallengedUnit.OfLegalContention l -> "legal " + l.id() + ";";
        case ChallengedUnit.OfFactualContention f -> "fact " + f.id() + ";";
        case ChallengedUnit.OfDenial d -> "denial " + d.id() + ";";
      });
    }
    assertEquals("paper P1;legal L1;fact F1;denial D1;", seen.toString());
  }

  @Test
  void aWithdrawalAndACorrectionRecordWhatWasWithdrawnOrCorrectedAndWhen() {
    ChallengedUnit unit = new ChallengedUnit.OfLegalContention(new ContentionId("L1"));
    Withdrawal withdrawal = new Withdrawal(unit, LocalDate.of(2000, 1, 20));
    assertEquals(unit, withdrawal.unit());
    assertEquals(LocalDate.of(2000, 1, 20), withdrawal.date());
    Correction correction = new Correction(unit, LocalDate.of(2000, 1, 21), Statement.of("The contention was restated (a placeholder)."));
    assertEquals(unit, correction.unit());
    assertEquals(LocalDate.of(2000, 1, 21), correction.date());
    assertEquals("The contention was restated (a placeholder).", correction.description().text());
    assertThrows(NullPointerException.class, () -> new Withdrawal(null, LocalDate.of(2000, 1, 20)));
    assertThrows(NullPointerException.class, () -> new Withdrawal(unit, null));
    assertThrows(NullPointerException.class, () -> new Correction(unit, LocalDate.of(2000, 1, 20), null));
  }

  @Test
  void unitsOfDifferentKindsAreNotEqualEvenWithTheSameIdText() {
    assertTrue(!new ChallengedUnit.OfFactualContention(new FactId("X1")).equals(new ChallengedUnit.OfLegalContention(new ContentionId("X1"))));
  }
}
