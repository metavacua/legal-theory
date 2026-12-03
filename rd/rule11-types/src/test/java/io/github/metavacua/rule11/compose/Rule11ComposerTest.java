package io.github.metavacua.rule11.compose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.app.Main;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.render.MarkdownRenderer;
import io.github.metavacua.rule11.support.Fixtures;

class Rule11ComposerTest {

  private final Rule11Composer composer = new Rule11Composer();
  private final MarkdownRenderer markdown = new MarkdownRenderer();

  @Test
  void anUnsignedPaperHasTheUnsignedPartAndNothingAboutSigners() {
    Document<UnsignedPart> d = composer.compose(Fixtures.everyKind());
    String text = markdown.render(d);
    assertTrue(text.contains("Unsigned."));
    assertTrue(text.contains("Address, e-mail address, and telephone number: —"));
    assertFalse(text.contains("attorney of record."), "an unsigned paper has no signer paragraph");
    assertFalse(text.contains("Signed:"));
  }

  @Test
  void aSignedPaperHasAParagraphForEachSignerAndTheSignedParagraph() {
    SignedPaper<Frcp11> signed = Fixtures.signed(Fixtures.everyKind());
    Document<SignedPart> d = composer.compose(signed);
    assertEquals(2, d.signature().signers().size());
    String text = markdown.render(d);
    assertTrue(text.contains("A. Fixture (a placeholder), attorney of record."));
    assertTrue(text.contains("B. Fixture (a placeholder), unrepresented party."));
    assertTrue(text.contains("Signed: 3 January 2000 (sha256:"));
    assertFalse(text.contains("Unsigned."));
  }

  @Test
  void theSameMethodNameGivesADocumentOfTheTypeOfTheState() {
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    assertInstanceOf(UnsignedPart.class, composer.compose(u).signature());
    assertInstanceOf(SignedPart.class, composer.compose(Fixtures.signed(u)).signature());
    assertInstanceOf(SignedPart.class, composer.compose((io.github.metavacua.rule11.domain.paper.Paper<Frcp11>) Fixtures.signed(u)).signature());
  }

  @Test
  void theSignaturesBindsTheContentOfTheDocument() {
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    assertTrue(Fixtures.signatureBinds(Fixtures.signed(u)));
    assertFalse(Fixtures.signatureBinds(Fixtures.signedOverOtherContent(u)));
  }

  @Test
  void theContentASignatureBindsDoesNotIncludeTheSignature() {
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    assertEquals(composer.compose(u).signedContent(), composer.compose(Fixtures.signed(u)).signedContent());
  }

  @Test
  void aPaperFromAStoreHasADocumentOnlyIfItsRegimeIsARule11Regime() {
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    io.github.metavacua.rule11.domain.paper.Paper<? extends io.github.metavacua.rule11.domain.regime.Regime> fromStore = u;
    assertTrue(Main.documentOf(composer, fromStore).isPresent());
    assertInstanceOf(SignedPart.class, Main.documentOf(composer, Fixtures.signed(u)).orElseThrow().signature());
    UnsignedPaper<io.github.metavacua.rule11.domain.regime.Ccp1287> california =
        UnsignedPaper.draft(new io.github.metavacua.rule11.domain.regime.Ccp1287(), u.header(), u.body());
    assertTrue(Main.documentOf(composer, california).isEmpty(), "the wording of section 128.7 was not read, so it has no document");
  }

  @Test
  void writesTheFixtureDocumentsForReading() throws IOException {
    Path dir = Path.of("target", "test-output");
    Files.createDirectories(dir);
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    Files.writeString(dir.resolve("fixture-unsigned.md"), markdown.render(composer.compose(u)));
    Files.writeString(dir.resolve("fixture-signed.md"), markdown.render(composer.compose(Fixtures.signed(u))));
    Files.writeString(dir.resolve("smallest.md"), markdown.render(composer.compose(Fixtures.smallest())));
  }
}
