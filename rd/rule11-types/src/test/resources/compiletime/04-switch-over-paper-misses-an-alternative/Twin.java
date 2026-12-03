// Twin of Violation.java: with both alternatives, and still no default, the switch is exhaustive.
// expect: compiles

import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;

class Twin {
  String describe(Paper<Frcp11> paper) {
    return switch (paper) {
      case UnsignedPaper<Frcp11> u -> "unsigned";
      case SignedPaper<Frcp11> s -> "signed";
    };
  }
}
