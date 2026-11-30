// Twin of Violation.java: the checked door, composeIfRule11, accepts the same paper and says whether it has a document.
// expect: compiles

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.regime.Regime;

class Twin {
  Object compose(Rule11Composer composer, Paper<? extends Regime> fromStore) {
    return composer.composeIfRule11(fromStore);
  }
}
