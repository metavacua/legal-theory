// Composing the document of a paper under a regime that is not a Rule 11 regime: the wording of California section 128.7 was not read, so it has no document.
// expect: compiler.err.cant.apply.symbols
// line: 11

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Ccp1287;

class Violation {
  Object compose(UnsignedPaper<Ccp1287> paper) {
    return new Rule11Composer().compose(paper);
  }
}
