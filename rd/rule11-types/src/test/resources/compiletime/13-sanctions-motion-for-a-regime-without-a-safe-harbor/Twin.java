// Twin of Violation.java: a regime that has the HasSafeHarbor capability, and is not a Rule 11 regime, is accepted: the motion demands the capability and nothing more.
// expect: compiles

import io.github.metavacua.rule11.domain.event.SanctionsMotion;
import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.domain.regime.ImproperPurposeScope;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.SourceStatus;
import java.time.Period;
import java.util.Set;

class Twin {
  /** A regime that has a safe harbor of its own and is not Rule 11. */
  record Harbor() implements HasSafeHarbor {
    @Override public String citation() { return "A regime with a safe harbor"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { return Set.of(); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
    @Override public Period safeHarbor() { return Period.ofDays(30); }
  }

  SanctionsMotion<Harbor> motion;
}
