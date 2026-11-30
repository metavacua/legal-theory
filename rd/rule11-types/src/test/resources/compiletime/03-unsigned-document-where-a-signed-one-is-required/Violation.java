// The document of an unsigned paper where a Document<SignedPart> is required: a Document<UnsignedPart> is not one.
// expect: compiler.err.prob.found.req
// line: 15

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;

class Violation {
  static void archive(Document<SignedPart> document) { }

  void file(Rule11Composer composer, UnsignedPaper<Frcp11> paper) {
    archive(composer.compose(paper));
  }
}
