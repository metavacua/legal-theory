// Twin of Violation.java: with both alternatives of Rule 11(b)(2), and still no default, the switch is exhaustive.
// expect: compiles

import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.legal.Warrant;

class Twin {
  String describe(Warrant warrant) {
    return switch (warrant) {
      case ExistingLaw e -> "existing law";
      case NonfrivolousArgument n -> "nonfrivolous argument";
    };
  }
}
