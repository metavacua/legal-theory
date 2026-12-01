package io.github.metavacua.rule11.compose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.compose.PaperRecipe.Field;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * Whether the digest in a signature is the digest of the paper's document: a mechanical test of the binding, not a judgement of the signature. A paper
 * signed over the digest of its own content binds; a paper whose identity or subdivision (b) is changed after it was signed does not; a paper whose
 * signer, signing date or affidavit is changed does, because subdivision (a) is not what is signed.
 */
class ComposerSignatureBindingTest {

  private final Rule11Composer composer = new Rule11Composer();

  private static final Set<Field> NOT_TEXT = EnumSet.of(Field.DENIAL_EVIDENCE_SOURCE, Field.ARGUMENT_MODE);

  @Test
  void aPaperSignedOverTheDigestOfItsOwnContentBinds() {
    assertTrue(Fixtures.signatureBinds(PaperRecipe.base().signedOverItsOwnContent()));
    assertTrue(Fixtures.signatureBinds(Fixtures.signed(Fixtures.everyKind())));
    assertTrue(Fixtures.signatureBinds(Fixtures.signed(Fixtures.smallest())));
  }

  @Test
  void aPaperSignedOverAnyOtherDigestDoesNotBind() {
    assertFalse(Fixtures.signatureBinds(Fixtures.signedOverOtherContent(Fixtures.everyKind())));
    assertFalse(Fixtures.signatureBinds(PaperRecipe.base().signedOver(Sha256.of("not the content"))));
    assertFalse(Fixtures.signatureBinds(PaperRecipe.base().signedOver(Sha256.of(""))));
  }

  @Test
  void theBindingIsTheEqualityOfTheDigestOfTheDocumentAndTheDigestInTheSignature() {
    SignedPaper<Frcp11> signed = PaperRecipe.base().signedOverItsOwnContent();
    assertEquals(composer.compose(signed).contentDigest().equals(signed.signature().contentDigest()), Fixtures.signatureBinds(signed));
    assertEquals(composer.compose(signed).contentDigest(), signed.signature().contentDigest());
  }

  @TestFactory
  Stream<DynamicTest> changingAnyTextOfTheIdentityOrOfSubdivisionBAfterSigningBreaksTheBinding() {
    Sha256 signedOver = composer.compose(PaperRecipe.base().unsigned()).contentDigest();
    return EnumSet.allOf(Field.class).stream().filter(f -> !f.signed() && !NOT_TEXT.contains(f)).map(f -> dynamicTest(f.name(), () ->
        assertFalse(Fixtures.signatureBinds(PaperRecipe.base().changed(f).signedOver(signedOver)), "the signature still binds after a change in " + f)));
  }

  @TestFactory
  Stream<DynamicTest> changingTheSignatureTheSignerOrTheAffidavitAfterSigningDoesNotBreakTheBinding() {
    Sha256 signedOver = composer.compose(PaperRecipe.base().unsigned()).contentDigest();
    return EnumSet.allOf(Field.class).stream().filter(Field::signed).map(f -> dynamicTest(f.name(), () ->
        assertTrue(Fixtures.signatureBinds(PaperRecipe.base().changed(f).signedOver(signedOver)), "a change in " + f + " is in subdivision (a), which is not what is signed")));
  }

  @TestFactory
  Stream<DynamicTest> aLinkAndAModeThatTheDocumentDoesNotShowAsTextAreNotBound() {
    Sha256 signedOver = composer.compose(PaperRecipe.base().unsigned()).contentDigest();
    return NOT_TEXT.stream().map(f -> dynamicTest(f.name(), () ->
        assertTrue(Fixtures.signatureBinds(PaperRecipe.base().changed(f).signedOver(signedOver)))));
  }

  @Test
  void twoSignersAreNotMoreBoundThanOne() {
    assertTrue(Fixtures.signatureBinds(Fixtures.signed(Fixtures.everyKind())), "two signers over the digest of the content");
    assertTrue(Fixtures.signatureBinds(PaperRecipe.base().signedOverItsOwnContent()), "one signer over the digest of the content");
  }
}
