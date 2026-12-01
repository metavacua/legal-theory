package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.support.Fixtures;
import io.github.metavacua.rule11.verify.ControlDocuments;

/** The generated documents against the OASIS Akoma Ntoso 3.0 schema, run by the JDK's validator. See {@link AknXsd} for where the schema is. */
class AknXsdTest {

  private final Rule11Composer composer = new Rule11Composer();
  private final AknRenderer renderer = AknSupport.renderer();

  private String akn(Paper<Frcp11> paper) { return renderer.render(composer.compose(paper)); }

  private void assertValid(String xml) { assertEquals(List.of(), AknXsd.errors(xml)); }

  // ------------------------------------------------------------------------------------------------ the documents are valid

  @Test
  void theUnsignedFixtureIsValid() { assertValid(akn(Fixtures.everyKind())); }

  @Test
  void theSignedFixtureIsValid() { assertValid(akn(Fixtures.signed(Fixtures.everyKind()))); }

  @Test
  void theSmallestPaperIsValid() { assertValid(akn(Fixtures.smallest())); }

  @Test
  void theSmallestPaperSignedIsValid() { assertValid(akn(Fixtures.signed(Fixtures.smallest()))); }

  @Test
  void aPaperThatStatesThatItDeniesNothingIsValid() { assertValid(akn(AknPapers.noDenialsStated())); }

  @Test
  void aPaperWarrantedByExistingLawAloneIsValid() { assertValid(akn(AknPapers.existingLawOnly())); }

  @Test
  void aPaperWithEveryModeOfArgumentIsValid() { assertValid(akn(AknPapers.everyMode())); }

  @Test
  void theDocumentIsValidWithTheMetadataOfTheRepositorysOwnCertification() throws IOException {
    AknRenderer real = AknSupport.renderer(AknSupport.originalMeta());
    assertValid(real.render(composer.compose(Fixtures.everyKind())));
    assertValid(real.render(composer.compose(Fixtures.signed(Fixtures.everyKind()))));
  }

  @Test
  void theSixControlDocumentsOfTheVerificationAreValid() {
    for (ControlDocuments.Control control : new ControlDocuments().all()) assertEquals(List.of(), AknXsd.errors(renderer.render(control.document())), control.name());
  }

  // ------------------------------------------------------------------------------------------------ the validator is a validator

  @Test
  void theRepositorysOwnCertificationIsValid() throws IOException {
    assertValid(AknSupport.originalXml());
  }

  private Document fixture() { return AknSupport.parse(akn(Fixtures.everyKind())); }

  @Test
  void aDocumentWithAnElementThatAkomaNtosoDoesNotHaveIsRefused() {
    Document d = fixture();
    Element body = AknSupport.elements(d, "mainBody").get(0);
    body.appendChild(d.createElementNS(AknSupport.AKN, "noSuchElement"));
    assertFalse(AknXsd.errors(d).isEmpty());
  }

  @Test
  void aDocWithoutANameIsRefused() {
    Document d = fixture();
    AknSupport.elements(d, "doc").get(0).removeAttribute("name");
    assertFalse(AknXsd.errors(d).isEmpty());
  }

  @Test
  void twoElementsWithTheSameEIdAreRefused() {
    Document d = fixture();
    AknSupport.byGuid(d, "FX-F3").setAttribute("eId", AknSupport.byGuid(d, "FX-F2").getAttribute("eId"));
    assertFalse(AknXsd.errors(d).isEmpty());
  }

  @Test
  void twoElementsWithTheSameGuidAreRefused() {
    Document d = fixture();
    AknSupport.byGuid(d, "FX-F3").setAttribute("GUID", "FX-F2");
    assertFalse(AknXsd.errors(d).isEmpty());
  }

  @Test
  void aRefWithoutAnHrefIsRefused() {
    Document d = fixture();
    AknSupport.elements(d, "ref").get(0).removeAttribute("href");
    assertFalse(AknXsd.errors(d).isEmpty());
  }

  @Test
  void aDateThatIsNotADateIsRefused() {
    Document d = fixture();
    AknSupport.elements(d, "docDate").get(0).setAttribute("date", "1 January 2000");
    assertFalse(AknXsd.errors(d).isEmpty());
  }

  // ------------------------------------------------------------------------------------------------ the schema is required

  @Test
  void aMissingSchemaFailsTheTestAndSaysWhereToGetIt() {
    Path missing = Path.of("target", "no-such-directory", "akomantoso30.xsd");
    AssertionFailedError e = assertThrows(AssertionFailedError.class, () -> AknXsd.compile(missing));
    assertTrue(e.getMessage().contains("is missing"), e.getMessage());
    assertTrue(e.getMessage().contains("curl"), e.getMessage());
    assertTrue(e.getMessage().contains(AknXsd.PROPERTY), e.getMessage());
  }
}
