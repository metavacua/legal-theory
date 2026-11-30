// A switch over the sealed FactSupport that leaves out Anticipated, with no default, is not exhaustive.
// expect: compiler.err.not.exhaustive
// line: 10

import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactSupport;

class Violation {
  String describe(FactSupport support) {
    return switch (support) {
      case Evidenced e -> "evidenced";
    };
  }
}
