package io.github.metavacua.rule11.domain.certification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.shared.Sha256;

/**
 * Rule 11(b), the lead-in: "By presenting to the court a pleading, written motion, or other paper--whether by signing, filing, submitting, or later
 * advocating it--an attorney or unrepresented party certifies that ...". The words of the lead-in are in every document (the lead-in section of (b), checked by
 * {@code SentencesTest} and by the oracles); what the model keeps besides is the presentation, as inert data like the events of subdivision (c): one act of
 * presenting a paper to a court, and the digest of what was presented. Nothing stores or writes a presentation, and nothing in the model performs one.
 */
class PresentationTest {

  private static final Presentation PRESENTATION = new Presentation(PresentingAct.FILING, new Court("A placeholder court"), LocalDate.of(2000, 1, 3), Sha256.of("content"));

  @Test
  void aPresentationRecordsTheActTheCourtTheDateAndTheDigestOfWhatWasPresented() {
    assertEquals(PresentingAct.FILING, PRESENTATION.act());
    assertEquals(new Court("A placeholder court"), PRESENTATION.court());
    assertEquals(LocalDate.of(2000, 1, 3), PRESENTATION.date());
    assertEquals(Sha256.of("content"), PRESENTATION.contentDigest());
    for (PresentingAct act : PresentingAct.values()) assertEquals(act, new Presentation(act, new Court("c"), LocalDate.of(2000, 1, 3), Sha256.of("x")).act());
  }

  @Test
  void aCourtNeedsAName() {
    assertThrows(IllegalArgumentException.class, () -> new Court(""));
    assertThrows(NullPointerException.class, () -> new Court(null));
  }
}
