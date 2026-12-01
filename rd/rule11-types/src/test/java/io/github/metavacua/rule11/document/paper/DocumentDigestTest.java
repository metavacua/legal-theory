package io.github.metavacua.rule11.document.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.compose.PaperRecipe;
import io.github.metavacua.rule11.compose.PaperRecipe.Field;
import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * What a signature binds. {@code Document.signedContent()} is the text of the identity and of subdivision (b), every heading and every sentence on a line
 * of its own, and not subdivision (a), which holds the signature itself; {@code contentDigest()} is the SHA-256 of that text as UTF-8. So the digest
 * changes when any sentence of (b) or of the identity changes, and does not change when only the signature, or what is not a text of the document, does.
 * The format is specified in {@code spec/xhtml-format.md}.
 */
class DocumentDigestTest {

  private final Rule11Composer composer = new Rule11Composer();

  /** The signed content of {@code Fixtures.smallest()}, written out from the rule's structure: the identity, then (b) with its lead-in and its four paragraphs. */
  private static final String SMALLEST = """
      The smallest fixture
      Other paper.
      The court: The fixture court (a placeholder).
      An unrepresented fixture (a placeholder).
      1 January 2000.
      Example v. Example (a placeholder).
      (b) Representations to the Court
      By presenting to the court a pleading, written motion, or other paper—whether by signing, filing, submitting, or later advocating it—an attorney or unrepresented party certifies that to the best of the person's knowledge, information, and belief, formed after an inquiry reasonable under the circumstances:
      (b)(1) Improper purpose
      This paper is a test fixture.
      (b)(2) Claims, defenses, and other legal contentions
      (b)(3) Factual contentions
      (b)(4) Denials of factual contentions
      """;

  /** The SHA-256 of {@link #SMALLEST} as UTF-8, computed with Python's hashlib and not with this code. */
  private static final String SMALLEST_DIGEST = "ed2773b1c955c5c739134e2fc029fde7667bd284c15dfd81a92576a53a3943ef";

  /** The fields that are not a text of the document: a link, and the mode of an argument that the document leaves to the author's own statement of it. */
  private static final Set<Field> NOT_TEXT = EnumSet.of(Field.DENIAL_EVIDENCE_SOURCE, Field.ARGUMENT_MODE);

  @Test
  void theSignedContentOfTheSmallestPaperIsItsIdentityThenSubdivisionBWithItsLeadInAndItsFourParagraphs() {
    assertEquals(SMALLEST, composer.compose(Fixtures.smallest()).signedContent());
  }

  @Test
  void theDigestIsTheSha256OfTheSignedContentAsAnotherImplementationComputesIt() {
    assertEquals(SMALLEST_DIGEST, composer.compose(Fixtures.smallest()).contentDigest().hex());
    assertEquals(Sha256.of(SMALLEST), composer.compose(Fixtures.smallest()).contentDigest());
  }

  @Test
  void theDigestOfAnyDocumentIsTheDigestOfItsSignedContent() {
    Document<UnsignedPart> d = composer.compose(Fixtures.everyKind());
    assertEquals(Sha256.of(d.signedContent()), d.contentDigest());
    assertEquals(d.contentDigest(), composer.compose(Fixtures.everyKind()).contentDigest(), "the same paper has the same digest each time");
  }

  @Test
  void aSignedAndAnUnsignedDocumentOfThePaperHaveTheSameSignedContent() {
    for (var paper : List.of(Fixtures.smallest(), Fixtures.everyKind())) {
      String unsigned = composer.compose(paper).signedContent();
      String signed = composer.compose(Fixtures.signed(paper)).signedContent();
      assertEquals(unsigned, signed);
    }
  }

  @Test
  void theSignedContentHasNothingOfSubdivisionA() {
    String content = composer.compose(Fixtures.signed(Fixtures.everyKind())).signedContent();
    for (String ofSubdivisionA : List.of("Signature", "Signed:", "Unsigned.", "Address, e-mail address", "A. Fixture (a placeholder), attorney of record", "Affidavit:", "sha256:")) {
      assertFalse(content.contains(ofSubdivisionA), "the signed content has '" + ofSubdivisionA + "'");
    }
    assertTrue(content.contains("(b) Representations to the Court"));
  }

  @Test
  void everyHeadingAndEverySentenceOfTheIdentityAndOfSubdivisionBIsOnALineOfItsOwnInDocumentOrder() {
    for (var paper : List.of(Fixtures.smallest(), Fixtures.everyKind(), PaperRecipe.base().unsigned())) {
      Document<UnsignedPart> d = composer.compose(paper);
      List<String> expected = new ArrayList<>();
      lines(d.identity(), expected);
      lines(d.representations(), expected);
      assertEquals(String.join("\n", expected) + "\n", d.signedContent());
      assertTrue(d.signedContent().endsWith("\n"));
      assertEquals(expected.stream().flatMap(String::lines).toList(), d.signedContent().lines().toList(), "a sentence of several lines (the means of derivation) is those lines of the content");
    }
  }

  private static void lines(Node node, List<String> into) {
    node.heading().ifPresent(h -> into.add(h.text()));
    for (Sentence s : node.sentences()) into.add(s.text());
    for (Node child : node.children()) lines(child, into);
  }

  @TestFactory
  Stream<DynamicTest> theDigestChangesWhenAnyTextOfTheIdentityOrOfSubdivisionBChanges() {
    Sha256 base = composer.compose(PaperRecipe.base().unsigned()).contentDigest();
    return EnumSet.allOf(Field.class).stream().filter(f -> !f.signed() && !NOT_TEXT.contains(f)).map(f -> dynamicTest(f.name(), () ->
        assertNotEquals(base, composer.compose(PaperRecipe.base().changed(f).unsigned()).contentDigest(), "a change in " + f + " leaves the digest as it was")));
  }

  @Test
  void theDigestsOfTheChangesAreAllDifferentFromEachOtherSoNoTwoChangesCancel() {
    Set<Sha256> seen = new HashSet<>();
    seen.add(composer.compose(PaperRecipe.base().unsigned()).contentDigest());
    for (Field f : Field.values()) {
      if (f.signed() || NOT_TEXT.contains(f)) continue;
      assertTrue(seen.add(composer.compose(PaperRecipe.base().changed(f).unsigned()).contentDigest()), "the change in " + f + " gives a digest that another change gave");
    }
  }

  @TestFactory
  Stream<DynamicTest> theDigestDoesNotChangeWhenOnlyTheSignatureOrTheAffidavitChanges() {
    Sha256 base = composer.compose(PaperRecipe.base().unsigned()).contentDigest();
    return EnumSet.allOf(Field.class).stream().filter(Field::signed).map(f -> dynamicTest(f.name(), () -> {
      PaperRecipe changed = PaperRecipe.base().changed(f);
      assertEquals(base, composer.compose(changed.unsigned()).contentDigest(), f + " of an unsigned paper");
      assertEquals(base, composer.compose(changed.signedOver(Sha256.of("anything"))).contentDigest(), f + " of a signed paper");
      assertTrue(composer.compose(changed.signedOver(Sha256.of("anything"))).signature() instanceof SignedPart);
    }));
  }

  @TestFactory
  Stream<DynamicTest> theDigestBindsTheTextOfTheDocumentAndNotALinkOrAModeThatIsNotShownAsText() {
    Sha256 base = composer.compose(PaperRecipe.base().unsigned()).contentDigest();
    return NOT_TEXT.stream().map(f -> dynamicTest(f.name(), () ->
        assertEquals(base, composer.compose(PaperRecipe.base().changed(f).unsigned()).contentDigest(), f + " is not a text of the document")));
  }

  @Test
  void theDigestInTheSignedParagraphIsTheDigestThatTheSignatureCarries() {
    var signed = PaperRecipe.base().signedOverItsOwnContent();
    Document<SignedPart> d = composer.compose(signed);
    assertEquals("sha256:" + signed.signature().contentDigest().hex(), d.signature().signed().signed().digest().text());
    assertEquals(signed.signature().contentDigest(), d.contentDigest(), "signed over its own content, the digest of the document is the one in the signature");
  }
}
