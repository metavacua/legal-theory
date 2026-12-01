// Several regimes may bind one paper, and a method demands exactly the ones it needs: a method that demands that Rule 11 and California section 128.7 both bind the
// paper does not accept a paper under Rule 11 alone.
// expect: compiler.err.cant.apply.symbol
// line: 17

import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Rule11;
import io.github.metavacua.rule11.domain.regime.Section1287;

class Violation {
  static <R extends Rule11 & Section1287> String boundByBoth(UnsignedPaper<R> paper) {
    return paper.regime().citation();
  }

  String call(UnsignedPaper<Frcp11> paper) {
    return boundByBoth(paper);
  }
}
