package io.github.metavacua.rule11.domain.certification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.signature.Signer;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Rule 11(b), the lead-in: "By presenting to the court a pleading, written motion, or other paper--whether by signing, filing, submitting, or later
 * advocating it--an attorney or unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry
 * reasonable under the circumstances". The model records the certification that a person made, the presentation, and the inquiry as data; whether the
 * inquiry was reasonable is for a reader.
 */
class CertificationTest {

  private static final Signer SIGNER = Samples.attorney("A. Attorney (a placeholder)");
  private static final Presentation PRESENTATION = new Presentation(PresentingAct.FILING, new Court("A placeholder court"), LocalDate.of(2000, 1, 3), Sha256.of("content"));
  private static final Inquiry INQUIRY = new Inquiry(List.of(Statement.of("records read (a placeholder)")), Statement.of("a week (a placeholder)"), Statement.of("none (a placeholder)"), LocalDate.of(2000, 1, 2));

  @Test
  void aCertificationRecordsWhoCertifiedByWhichActToWhatStandardAfterWhatInquiry() {
    Certification<Frcp11> c = new Certification<>(new Frcp11(), SIGNER, PRESENTATION, Attitude.ALL, INQUIRY);
    assertEquals(new Frcp11(), c.regime());
    assertEquals(SIGNER, c.certifier());
    assertEquals(PresentingAct.FILING, c.presentation().act());
    assertEquals(EnumSet.of(Attitude.KNOWLEDGE, Attitude.INFORMATION, Attitude.BELIEF), c.standard());
    assertEquals(INQUIRY, c.inquiry());
  }

  @Test
  void aCertificationIsMadeUnderAnyRegime() {
    Certification<Ccp1287> c = new Certification<>(new Ccp1287(), SIGNER, PRESENTATION, Set.of(Attitude.BELIEF), INQUIRY);
    assertEquals(new Ccp1287(), c.regime());
  }

  @Test
  void theStandardIsCopiedAndCannotBeChanged() {
    Set<Attitude> given = new HashSet<>(Set.of(Attitude.KNOWLEDGE));
    Certification<Frcp11> c = new Certification<>(new Frcp11(), SIGNER, PRESENTATION, given, INQUIRY);
    given.add(Attitude.BELIEF);
    assertEquals(Set.of(Attitude.KNOWLEDGE), c.standard());
    assertThrows(UnsupportedOperationException.class, () -> c.standard().add(Attitude.INFORMATION));
    assertThrows(UnsupportedOperationException.class, () -> Attitude.ALL.remove(Attitude.BELIEF));
  }

  @Test
  void theInquiryKeepsTheSourcesConsultedInOrderAndCopiesThem() {
    List<Statement> given = new ArrayList<>(List.of(Statement.of("first"), Statement.of("second")));
    Inquiry inquiry = new Inquiry(given, Statement.of("time"), Statement.of("reliance"), LocalDate.of(2000, 1, 2));
    given.clear();
    assertEquals(List.of(Statement.of("first"), Statement.of("second")), inquiry.sourcesConsulted());
    assertThrows(UnsupportedOperationException.class, () -> inquiry.sourcesConsulted().add(Statement.of("third")));
    assertEquals(List.of(), new Inquiry(List.of(), Statement.of("time"), Statement.of("reliance"), LocalDate.of(2000, 1, 2)).sourcesConsulted(), "an inquiry may have consulted nothing: the model records it, a reader judges it");
  }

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
