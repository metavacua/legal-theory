// Twin of Violation.java: Regime is open on purpose (regimes are not exclusive), so a new implementor of it compiles.
// expect: compiles

import io.github.metavacua.rule11.domain.regime.ImproperPurposeScope;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.SourceStatus;
import java.util.Set;

record Twin() implements Regime {
  @Override public String citation() { return "A regime of another jurisdiction"; }
  @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.PRIMARILY; }
  @Override public Set<PaperCategory> excludedCategories() { return Set.of(); }
  @Override public SourceStatus sourceStatus() { return SourceStatus.SECONDARY_ONLY; }
}
