package io.github.metavacua.rule11.render.akn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.compose.Rule11Composer;

/**
 * The hand-made pair of files on which {@code tools/roundtrip.py} is tested: that the files are what they claim to be, whether or not {@code python3} is here to
 * run the script. The original is in the layout of the repository's certification and the regenerated file is in the layout of the renderer.
 */
class HandMadePairTest {

  private static String resource(String name) throws IOException {
    try (InputStream in = HandMadePairTest.class.getResourceAsStream("/akn/" + name)) {
      if (in == null) throw new IllegalStateException("the test resource akn/" + name + " is missing");
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static List<String> sentencesOf(String xml) {
    return AknSupport.elements(AknSupport.parse(xml), "p").stream().map(p -> p.getTextContent()).toList();
  }

  @Test
  void theOriginalIsValidAkomaNtosoInTheLayoutOfTheRepositorysCertification() throws IOException {
    assertEquals(List.of(), AknXsd.errors(resource("roundtrip-original.akn.xml")));
  }

  @Test
  void theRegeneratedFileIsValidAkomaNtoso() throws IOException {
    assertEquals(List.of(), AknXsd.errors(resource("roundtrip-regenerated.akn.xml")));
  }

  @Test
  void theRegeneratedFileSatisfiesTheRulesOfRule11() throws IOException {
    assumeTrue(Python.hasLxml(), "python3 with lxml is not available here, so the rules of spec/rule11-akn.sch are not run");
    assertEquals(List.of(), new AknSchematron().failures(AknSupport.parse(resource("roundtrip-regenerated.akn.xml"))));
  }

  @Test
  void theRegeneratedFileSaysWhatTheRendererSaysForTheSamePaper() throws IOException {
    String rendered = AknSupport.renderer().render(new Rule11Composer().compose(AknPapers.certificationShape()));
    assertEquals(sentencesOf(rendered), sentencesOf(resource("roundtrip-regenerated.akn.xml")));
  }
}
