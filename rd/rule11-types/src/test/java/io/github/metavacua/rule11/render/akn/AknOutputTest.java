package io.github.metavacua.rule11.render.akn;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.support.Fixtures;

class AknOutputTest {

  @Test
  void writesTheFixturesForReading() throws IOException {
    Path dir = Path.of("target", "test-output");
    Files.createDirectories(dir);
    Rule11Composer composer = new Rule11Composer();
    AknRenderer akn = AknSupport.renderer();
    UnsignedPaper<Frcp11> u = Fixtures.everyKind();
    Files.writeString(dir.resolve("fixture-unsigned.akn.xml"), akn.render(composer.compose(u)));
    Files.writeString(dir.resolve("fixture-signed.akn.xml"), akn.render(composer.compose(Fixtures.signed(u))));
    Files.writeString(dir.resolve("smallest.akn.xml"), akn.render(composer.compose(Fixtures.smallest())));
    Files.writeString(dir.resolve("certification-shape.akn.xml"), akn.render(composer.compose(AknPapers.certificationShape())));
  }
}
