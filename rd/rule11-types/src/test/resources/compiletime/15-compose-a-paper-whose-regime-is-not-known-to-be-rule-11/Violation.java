// A paper that came from a store, whose regime is known only as a Regime, cannot be composed directly: the regime might not be a Rule 11 regime.
// expect: compiler.err.cant.apply.symbols
// line: 11

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.regime.Regime;

class Violation {
  Object compose(Rule11Composer composer, Paper<? extends Regime> fromStore) {
    return composer.compose(fromStore);
  }
}
