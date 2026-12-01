package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.render.LinkPolicy;

/** The small types around the renderer: the options and the reference to the metadata. */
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
}
