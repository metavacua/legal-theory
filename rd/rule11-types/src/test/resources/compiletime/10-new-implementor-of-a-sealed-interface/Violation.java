// A third kind of warrant: Warrant is sealed, and Rule 11(b)(2) has exactly two, so a new implementor is refused.
// expect: compiler.err.cant.inherit.from.sealed
// line: 7

import io.github.metavacua.rule11.domain.legal.Warrant;

record Violation() implements Warrant {
}
