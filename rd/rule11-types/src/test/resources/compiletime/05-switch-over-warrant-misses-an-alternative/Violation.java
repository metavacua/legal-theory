// A switch over the sealed Warrant that leaves out NonfrivolousArgument, with no default, is not exhaustive.
// expect: compiler.err.not.exhaustive
// line: 10

import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.Warrant;

class Violation {
  String describe(Warrant warrant) {
    return switch (warrant) {
      case ExistingLaw e -> "existing law";
    };
  }
}
