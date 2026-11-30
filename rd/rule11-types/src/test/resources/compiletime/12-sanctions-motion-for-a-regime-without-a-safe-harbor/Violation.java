// A motion for sanctions under a regime that is a Regime but has no safe harbor: the type argument must have the HasSafeHarbor capability.
// expect: compiler.err.not.within.bounds
// line: 21

import io.github.metavacua.rule11.domain.event.SanctionsMotion;
import io.github.metavacua.rule11.domain.regime.ImproperPurposeScope;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.SourceStatus;
import java.util.Set;

class Violation {
  /** A regime that has no safe harbor: it is a Regime and not a HasSafeHarbor. */
  record NoHarbor() implements Regime {
    @Override public String citation() { return "A regime with no safe harbor"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { return Set.of(); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
  }

  SanctionsMotion<NoHarbor> motion;
}
