package io.github.metavacua.rule11.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.DocumentWalk;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Paragraph;
import io.github.metavacua.rule11.document.RuleWords;
import io.github.metavacua.rule11.document.Section;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The depth of a heading in the outline, which the Markdown and the XHTML renderers share: the title is the first, a part the second, a section the third, a subsection
 * the fourth, and a paragraph the fourth in a section and the fifth in a subsection.
 */
class HeadingLevelsTest {

  private final HeadingLevels levels = new HeadingLevels();
  private final Document<? extends SignaturePart> document = new Rule11Composer().compose(Fixtures.signed(Fixtures.everyKind()));

  /** The depth of the heading of each node of the fixture that has one, by the node's id. */
  private Map<String, Integer> depths() {
    Map<String, Integer> out = new LinkedHashMap<>();
    for (DocumentWalk.Placed placed : new DocumentWalk(document).placed()) {
      if (placed.parent().isPresent() && placed.node().heading().isPresent()) out.put(placed.node().id(), levels.of(placed.node(), placed.parent().get()));
    }
    return out;
  }

  @Test
  void theTitleIsTheFirstAPartTheSecondASectionTheThirdASubsectionTheFourthAndAParagraphTheFourthInASectionAndTheFifthInASubsection() {
    Map<String, Integer> depths = depths();
    assertEquals(1, depths.get("identity"), "the title of the paper");
    assertEquals(2, depths.get("a"));
    assertEquals(2, depths.get("b"));
    assertEquals(3, depths.get("b_1"));
    assertEquals(3, depths.get("b_2"));
    assertEquals(3, depths.get("b_3"));
    assertEquals(3, depths.get("b_4"));
    assertEquals(4, depths.get("b_3_supported"), "a subsection");
    assertEquals(4, depths.get("b_4_warranted"), "a subsection");
    assertEquals(4, depths.get("FX-L1"), "a paragraph that stands in a section");
    assertEquals(5, depths.get("FX-F1"), "a paragraph that stands in a subsection");
    assertEquals(5, depths.get("FX-D1"), "a paragraph that stands in a subsection");
  }

  @Test
  void everyHeadedNodeOfTheFixtureHasADepthFromOneToFive() {
    assertEquals(true, depths().values().stream().allMatch(depth -> depth >= 1 && depth <= 5), depths().toString());
    assertEquals(1, depths().values().stream().filter(depth -> depth == 1).count(), "only the title is the first");
  }

  /** A section that has the id of the identity and is not the identity. */
  private record Impostor() implements Section {
    @Override public String id() { return "identity"; }
    @Override public Optional<Heading> heading() { return Optional.of(Heading.of(RuleWords.SIGNATURE)); }
    @Override public List<Node> children() { return List.of(); }
  }

  @Test
  void theTitleIsKnownByItsTypeAndNotByItsId() {
    Impostor impostor = new Impostor();
    assertEquals("identity", impostor.id());
    assertEquals(3, levels.of(impostor, document.representations()), "a section that is not the identity is a section, whatever it is called");
    assertEquals(1, levels.of(document.identity(), document));
  }

  /** A paragraph that is not one of the document's, so that the depth is decided by where it stands and by nothing that it is called. */
  private record Anything() implements Paragraph {
    @Override public String id() { return "a_unsigned"; }
    @Override public Optional<Heading> heading() { return Optional.of(Heading.item(1)); }
    @Override public List<Sentence> sentences() { return List.of(); }
  }

  @Test
  void aParagraphIsDeeperInASubsectionAndNotForAnyIdThatItHas() {
    Node subsection = document.representations().children().stream().filter(n -> n.id().equals("b_3")).findFirst().orElseThrow().children().getFirst();
    assertEquals(5, levels.of(new Anything(), subsection));
    assertEquals(4, levels.of(new Anything(), document.representations()));
  }

  @Test
  void theDocumentItselfIsNotHeaded() {
    assertThrows(IllegalArgumentException.class, () -> levels.of(document, document));
  }
}
