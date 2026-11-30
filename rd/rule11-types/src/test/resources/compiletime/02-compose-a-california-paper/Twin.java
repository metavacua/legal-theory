// Twin of Violation.java: the same call on a paper under Rule 11 compiles.
// expect: compiles

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;

class Twin {
  Object compose(UnsignedPaper<Frcp11> paper) {
    return new Rule11Composer().compose(paper);
  }
}
