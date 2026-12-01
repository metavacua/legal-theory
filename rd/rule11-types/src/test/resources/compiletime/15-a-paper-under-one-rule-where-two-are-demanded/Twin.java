// Twin of Violation.java: the same method, called with a paper under the regime that both rules bind, compiles.
// expect: compiles

import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11AndCcp1287;
import io.github.metavacua.rule11.domain.regime.Rule11;
import io.github.metavacua.rule11.domain.regime.Section1287;

class Twin {
  static <R extends Rule11 & Section1287> String boundByBoth(UnsignedPaper<R> paper) {
    return paper.regime().citation();
  }

  String call(UnsignedPaper<Frcp11AndCcp1287> paper) {
    return boundByBoth(paper);
  }
}
