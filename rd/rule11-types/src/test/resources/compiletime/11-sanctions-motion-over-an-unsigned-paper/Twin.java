// Twin of Violation.java: the same motion over a signed paper compiles.
// expect: compiles

import io.github.metavacua.rule11.domain.event.SanctionsMotion;
import io.github.metavacua.rule11.domain.event.Service;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.shared.Statement;

class Twin {
  SanctionsMotion<Frcp11> motion(SignedPaper<Frcp11> paper, Statement conduct, Service service) {
    return new SanctionsMotion<Frcp11>(paper, conduct, service);
  }
}
