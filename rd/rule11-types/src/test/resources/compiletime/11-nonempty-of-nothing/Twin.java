// Twin of Violation.java: NonEmpty.of with one argument compiles.
// expect: compiles

import io.github.metavacua.rule11.shared.NonEmpty;

class Twin {
  NonEmpty<String> one() {
    return NonEmpty.of("one");
  }
}
