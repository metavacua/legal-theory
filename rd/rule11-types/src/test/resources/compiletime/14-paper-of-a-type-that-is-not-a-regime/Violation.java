// A paper presented under something that is not a regime: the type argument of Paper must be a Regime.
// expect: compiler.err.not.within.bounds
// line: 8

import io.github.metavacua.rule11.domain.paper.Paper;

class Violation {
  Paper<String> paper;
}
