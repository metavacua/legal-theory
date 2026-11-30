// NonEmpty.of() with no argument: a one-or-more list cannot be built from nothing.
// expect: compiler.err.cant.apply.symbol
// line: 9

import io.github.metavacua.rule11.shared.NonEmpty;

class Violation {
  NonEmpty<String> none() {
    return NonEmpty.of();
  }
}
