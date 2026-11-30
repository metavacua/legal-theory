// Twin of Violation.java: the document of a signed paper is a Document<SignedPart>, and compiles in the same place.
// expect: compiles

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;

class Twin {
  static void archive(Document<SignedPart> document) { }

  void file(Rule11Composer composer, SignedPaper<Frcp11> paper) {
    archive(composer.compose(paper));
  }
}
