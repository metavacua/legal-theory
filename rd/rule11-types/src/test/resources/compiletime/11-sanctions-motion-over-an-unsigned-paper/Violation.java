// A motion for sanctions over an unsigned paper: only a signed paper, one that has been presented, can be challenged.
// expect: compiler.err.prob.found.req
// line: 13

import io.github.metavacua.rule11.domain.event.SanctionsMotion;
import io.github.metavacua.rule11.domain.event.Service;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.shared.Statement;

class Violation {
  SanctionsMotion<Frcp11> motion(UnsignedPaper<Frcp11> paper, Statement conduct, Service service) {
    return new SanctionsMotion<Frcp11>(paper, conduct, service);
  }
}
