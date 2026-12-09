// A switch over the sealed Paper that leaves out SignedPaper, with no default, is not exhaustive.
// expect: compiler.err.not.exhaustive
// line: 11

import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;

class Violation {
  String describe(Paper<Frcp11> paper) {
    return switch (paper) {
      case UnsignedPaper<Frcp11> u -> "unsigned";
    };
  }
}
