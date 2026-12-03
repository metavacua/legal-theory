package io.github.metavacua.rule11.compose;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import io.github.metavacua.rule11.app.Main;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.TestRegimes;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Frcp11AndCcp1287;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.render.LinkPolicy;
import io.github.metavacua.rule11.render.MarkdownRenderer;
import io.github.metavacua.rule11.render.Renderer;
import io.github.metavacua.rule11.render.XhtmlRenderer;
import io.github.metavacua.rule11.render.akn.AknOptions;
import io.github.metavacua.rule11.render.akn.AknRenderer;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * What the composer will not do. It composes the document only of a paper under a Rule 11 regime, and the compiler says so (see the compile-time cases);
 * a paper that arrives from a store with a regime that is only a regime has a document only if the regime is a Rule 11 one. A paper whose category the
 * rule excludes has none. A text that XML cannot carry is a text like any other until it is written as XML, and then it is refused.
 */
class ComposerRefusalsTest {

  /** A text with a character that XML 1.0 forbids. */
  private static final String BAD = "A\u0001B";

  private final Rule11Composer composer = new Rule11Composer();

  /**
   * {@code Node.id()} is unique within a document, and so is the {@code data-id} that a format writes. A paper that would have two nodes of one id is not a paper:
   * a contention cannot be called {@code identity} or {@code b_2}, which the structure of the document uses for nodes of its own, and cannot have the id of the paper
   * (see {@code BodyTest} and {@code StructureIdsTest}), so the composer is never given one. The document's own check of its ids is the backstop of these, and has a test of its own
   * ({@code DocumentStructureTest}).
   */
  @TestFactory
  Stream<DynamicTest> aPaperWhoseContentionHasAnIdThatTheDocumentUsesIsNotAPaperAndSoHasNoDocumentToCompose() {
    ExistingLaw law = new ExistingLaw(List.of(Samples.authority("AU1", "A statute (a placeholder)")));
    return Stream.of("identity", "b_2", "S1").map(id -> dynamicTest(id, () -> {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Samples.pleading(
          Samples.body(List.of(Samples.legal(id, 1, "A legal contention (a placeholder).", law)), List.of(), new Denials.None(), List.of(), new NotRequired())));
      assertTrue(e.getMessage().contains(id), e.getMessage());
    }));
  }

  @Test
  void aLegalAndAFactualContentionThatShareAnIdAreNotAPaperAtAll() {
    ExistingLaw law = new ExistingLaw(List.of(Samples.authority("AU1", "A statute (a placeholder)")));
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Samples.body(
        List.of(Samples.legal("X1", 1, "A legal contention (a placeholder).", law)),
        List.of(Samples.fact("X1", 1, "A fact (a placeholder).", new Anticipated(Optional.of(Statement.of("a record")), Optional.empty(), Optional.empty(), Optional.empty()))),
        new Denials.None(), List.of(), new NotRequired()));
    assertTrue(e.getMessage().contains("the id X1 is used by a legal contention and by a factual contention"), e.getMessage());
  }

  @Test
  void theSamePaperWithDistinctIdsHasADocument() {
    ExistingLaw law = new ExistingLaw(List.of(Samples.authority("AU1", "A statute (a placeholder)")));
    Body body = Samples.body(
        List.of(Samples.legal("L1", 1, "A legal contention (a placeholder).", law)),
        List.of(Samples.fact("F1", 1, "A fact (a placeholder).", new Anticipated(Optional.of(Statement.of("a record")), Optional.empty(), Optional.empty(), Optional.empty()))),
        new Denials.None(), List.of(), new NotRequired());
    assertDoesNotThrow(() -> composer.compose(Samples.pleading(body)));
  }

  @TestFactory
  Stream<DynamicTest> aRule11RegimeThatDoesNotExcludeDiscoveryStillHasNoDocumentOfADiscoveryPaper() {
    // The domain admits the paper (the regime does not exclude it) and the composer, which has only the words of Rule 11(a), cannot say what category it is.
    return PaperCategory.DISCOVERY.stream().map(category -> dynamicTest(category.name(), () -> {
      UnsignedPaper<TestRegimes.ExcludesNothing> paper = Samples.paperOf(new TestRegimes.ExcludesNothing(), category, Samples.emptyBody());
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> composer.compose(paper));
      assertTrue(e.getMessage().contains("outside Rule 11(d)") && e.getMessage().contains(category.name()), e.getMessage());
    }));
  }

  @TestFactory
  Stream<DynamicTest> theDocumentOfAPaperDoesNotDependOnWhichRule11RegimeItIsUnder() {
    return Stream.of(PaperCategory.PLEADING, PaperCategory.WRITTEN_MOTION, PaperCategory.OTHER_PAPER).map(category -> dynamicTest(category.name(), () -> {
      Body body = Fixtures.everyKind().body();
      assertEquals(composer.compose(Samples.paperOf(new Frcp11(), category, body)), composer.compose(Samples.paperOf(new TestRegimes.ExcludesNothing(), category, body)));
      assertEquals(composer.compose(Samples.paperOf(new Frcp11(), category, body)), composer.compose(Samples.paperOf(new Frcp11AndCcp1287(), category, body)),
          "a paper that section 128.7 binds as well has the words of Rule 11, which is a Rule 11 regime");
    }));
  }

  @Test
  void aPaperFromAStoreHasADocumentIfItsRegimeIsARule11RegimeInEitherStateAndNotOtherwise() {
    UnsignedPaper<Frcp11> rule11 = Fixtures.everyKind();
    Paper<? extends Regime> fromStore = rule11;
    assertTrue(Main.documentOf(composer, fromStore).isPresent());
    assertTrue(Main.documentOf(composer, Fixtures.signed(rule11)).isPresent());

    Paper<? extends Regime> another = Samples.paperOf(new TestRegimes.ExcludesNothing(), PaperCategory.PLEADING, Samples.emptyBody());
    assertTrue(Main.documentOf(composer, another).isPresent(), "any Rule 11 regime has the words of Rule 11");
    Paper<? extends Regime> both = Samples.paperOf(new Frcp11AndCcp1287(), PaperCategory.PLEADING, Samples.emptyBody());
    assertTrue(Main.documentOf(composer, both).isPresent(), "a regime that is Rule 11 and section 128.7 is a Rule 11 regime");

    UnsignedPaper<Ccp1287> california = Samples.paperOf(new Ccp1287(), PaperCategory.PLEADING, Samples.emptyBody());
    assertEquals(Optional.empty(), Main.documentOf(composer, california));
    assertEquals(Optional.empty(), Main.documentOf(composer, california.sign(new Signature(Fixtures.signers(), LocalDate.of(2000, 1, 3), Sha256.of("x")))));

    UnsignedPaper<TestRegimes.Plain> plain = Samples.paperOf(new TestRegimes.Plain(), PaperCategory.OTHER_PAPER, Samples.emptyBody());
    assertEquals(Optional.empty(), Main.documentOf(composer, plain), "a regime that is only a Regime has no words");
  }

  @Test
  void theDocumentOfAPaperFromAStoreIsTheDocumentOfThePaperBuiltAtItsNarrowerType() {
    UnsignedPaper<Frcp11> paper = Fixtures.everyKind();
    Paper<? extends Regime> fromStore = paper;
    assertEquals(composer.compose(paper), Main.documentOf(composer, fromStore).orElseThrow());
    assertEquals(composer.compose(Fixtures.signed(paper)), Main.documentOf(composer, Fixtures.signed(paper)).orElseThrow());
  }

  /**
   * The domain keeps these as plain text, and accepts a control character in each; so does the composer, and the Markdown renderer writes it. A format that
   * cannot hold it refuses it when it writes: the XHTML and the Akoma Ntoso renderers, with the message of the JDK's DOM, whichever of these places the text is in.
   */
  @TestFactory
  Stream<DynamicTest> aTextThatXmlCannotCarryIsAcceptedByTheDomainAndTheComposerAndRefusedWhenTheDocumentIsWrittenAsXml() {
    record Case(String where, Supplier<Paper<Frcp11>> paper) { }
    String bad = BAD;
    Header header = Samples.header("S1", PaperCategory.PLEADING);
    return Stream.<Case>of(
        new Case("the name of the court", () -> UnsignedPaper.draft(new Frcp11(),
            new Header(header.id(), header.category(), header.title(), Optional.of(new Court(bad)), header.matter(), header.proponent(), header.date()), Samples.emptyBody())),
        new Case("the citation of an authority", () -> Samples.pleading(Samples.bodyOfLegal(Samples.legal("L1", 1, "One (a placeholder).",
            new ExistingLaw(List.of(Samples.authority("AU1", bad))))))),
        new Case("the name of a signer", () -> Fixtures.smallest().sign(new Signature(
            List.of(new AttorneyOfRecord(bad, Samples.contact("A"))), LocalDate.of(2000, 1, 3), Sha256.of("x")))),
        new Case("the address of a signer", () -> Fixtures.smallest().sign(new Signature(
            List.of(new AttorneyOfRecord("A. Signer", new ContactDetails(bad, "a@example.invalid", "+0"))), LocalDate.of(2000, 1, 3), Sha256.of("x")))))
        .map(c -> dynamicTest(c.where(), () -> {
          Paper<Frcp11> paper = assertDoesNotThrow(() -> c.paper().get(), "the domain accepts " + c.where());
          Document<? extends SignaturePart> document = assertDoesNotThrow(() -> composeWhicheverTheState(paper), "the composer accepts " + c.where());
          assertTrue(new MarkdownRenderer().render(document).contains(BAD), "Markdown can write it");
          for (Renderer xml : List.of(new XhtmlRenderer(LinkPolicy.AS_GIVEN), new AknRenderer("<meta xmlns=\"http://docs.oasis-open.org/legaldocml/ns/akn/3.0\"/>", new AknOptions(link -> link)))) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> xml.render(document), xml.getClass().getSimpleName());
            assertTrue(e.getMessage().contains("InvalidXMLCharInDOM") && e.getMessage().contains("0x1"), e.getMessage());
          }
        }));
  }

  private Document<? extends SignaturePart> composeWhicheverTheState(Paper<Frcp11> paper) { return composer.compose(paper); }
}
