package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.document.Level;

/** The small types around the renderer: the options, the reference to the metadata, the names of the elements. */
class AknOptionsTest {

  private static final LinkPolicy LINKS = link -> link;

  @Test
  void optionsWithoutAProponentHaveNone() {
    assertEquals(Optional.empty(), new AknOptions(LINKS).proponent());
  }

  @Test
  void aProponentCanBeAddedAndItsReferenceIsWrittenAsRefersTo() {
    AknOptions options = new AknOptions(LINKS).withProponent(MetaReference.parse("#mclean"));
    assertEquals("#mclean", options.proponent().orElseThrow().refersTo());
    assertEquals(new MetaReference("mclean"), options.proponent().orElseThrow());
    assertEquals(LINKS, options.links());
  }

  @Test
  void optionsRefuseNull() {
    assertThrows(NullPointerException.class, () -> new AknOptions(null, LINKS));
    assertThrows(NullPointerException.class, () -> new AknOptions(Optional.empty(), null));
  }

  @Test
  void aReferenceStartsWithANumberSignAndNamesAnId() {
    assertEquals("mclean", MetaReference.parse("#mclean").eId());
    assertEquals("#existing-law", new MetaReference("existing-law").refersTo());
    assertThrows(IllegalArgumentException.class, () -> MetaReference.parse("mclean"));
    assertThrows(IllegalArgumentException.class, () -> MetaReference.parse("#"));
    assertThrows(IllegalArgumentException.class, () -> MetaReference.parse("#a b"));
    assertThrows(IllegalArgumentException.class, () -> new MetaReference("#a"));
    assertThrows(IllegalArgumentException.class, () -> new MetaReference(""));
  }

  @Test
  void theElementsTheRendererWritesAreClosedAndAllInTheAkomaNtosoNamespace() {
    for (AknTag tag : AknTag.values()) assertEquals("http://docs.oasis-open.org/legaldocml/ns/akn/3.0", tag.namespace(), tag.name());
    assertEquals(AknTag.values().length, java.util.Arrays.stream(AknTag.values()).map(AknTag::local).distinct().count(), "every element has its own name");
  }

  @Test
  void anElementThatHoldsTextIsInlineAndOneThatHoldsOnlyElementsIsNot() {
    for (AknTag tag : new AknTag[] { AknTag.P, AknTag.NUM, AknTag.HEADING, AknTag.DOC_TITLE, AknTag.DOC_PROPONENT, AknTag.DOC_DATE, AknTag.REF }) assertEquals(true, tag.inline(), tag.name());
    for (AknTag tag : new AknTag[] { AknTag.AKOMA_NTOSO, AknTag.DOC, AknTag.PREFACE, AknTag.MAIN_BODY, AknTag.PART, AknTag.SECTION, AknTag.SUBSECTION, AknTag.PARAGRAPH, AknTag.CONTENT }) {
      assertEquals(false, tag.inline(), tag.name());
    }
  }

  @Test
  void everyLevelBelowTheDocumentHasItsElementAndTheDocumentHasNone() {
    assertEquals(AknTag.PART, AknTag.of(Level.PART));
    assertEquals(AknTag.SECTION, AknTag.of(Level.SECTION));
    assertEquals(AknTag.SUBSECTION, AknTag.of(Level.SUBSECTION));
    assertEquals(AknTag.PARAGRAPH, AknTag.of(Level.PARAGRAPH));
    assertThrows(IllegalArgumentException.class, () -> AknTag.of(Level.DOCUMENT));
  }

  @Test
  void aGenericTagNeedsALocalName() {
    assertThrows(IllegalArgumentException.class, () -> new GenericTag("", " ", false));
    assertThrows(NullPointerException.class, () -> new GenericTag(null, "x", false));
  }
}
