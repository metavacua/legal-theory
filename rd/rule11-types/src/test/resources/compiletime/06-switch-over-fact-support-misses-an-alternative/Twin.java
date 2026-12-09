// Twin of Violation.java: with both alternatives of Rule 11(b)(3), and still no default, the switch is exhaustive.
// expect: compiles

import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactSupport;

class Twin {
  String describe(FactSupport support) {
    return switch (support) {
      case Evidenced e -> "evidenced";
      case Anticipated a -> "anticipated";
    };
  }
}
