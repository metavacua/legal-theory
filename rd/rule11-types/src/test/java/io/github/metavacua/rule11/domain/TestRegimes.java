package io.github.metavacua.rule11.domain;

import java.time.Period;
import java.util.EnumSet;
import java.util.Set;

import io.github.metavacua.rule11.domain.regime.HasSafeHarbor;
import io.github.metavacua.rule11.domain.regime.ImproperPurposeScope;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.Rule11;
import io.github.metavacua.rule11.domain.regime.SourceStatus;

/**
 * Small regimes made for the tests, because the model's regimes are open on purpose: a test can say what a regime that excludes nothing, or excludes only
 * disclosures, or has another safe harbor, does to the rule's types, without touching Frcp11.
 */
public final class TestRegimes {

  private TestRegimes() { }

  /** A Rule 11 regime that excludes no category of paper: not Rule 11(d), so a paper of a discovery category can be built under it. It has no safe harbor: that the wording is loaded does not imply one. */
  public record ExcludesNothing() implements Rule11 {
    @Override public String citation() { return "A test regime that excludes nothing"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { return Set.of(); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
  }

  /** A regime that excludes disclosures only. */
  public record ExcludesDisclosuresOnly() implements Regime {
    @Override public String citation() { return "A test regime that excludes disclosures"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.PRIMARILY; }
    @Override public Set<PaperCategory> excludedCategories() { return EnumSet.of(PaperCategory.DISCLOSURE); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.SECONDARY_ONLY; }
  }

  /** A regime with a safe harbor of fourteen days ("or within another time the court sets"). */
  public record FortnightHarbor() implements HasSafeHarbor {
    @Override public String citation() { return "A test regime with a fortnight"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { return PaperCategory.DISCOVERY; }
    @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
    @Override public Period safeHarbor() { return Period.ofDays(14); }
  }

  /** A regime with a mistake in it: the set of categories it excludes cannot be read. It stands for a bug in a program, which is not a fact about any paper. */
  public record ExcludesFails() implements Regime {
    @Override public String citation() { return "A test regime whose exclusions cannot be read"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { throw new UnsupportedOperationException("a mistake in the regime"); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.PRIMARY_TEXT; }
  }

  /** A regime whose safe harbor is no days at all: the model can say it, and the store cannot hold it. */
  public record NoDaysHarbor() implements HasSafeHarbor {
    @Override public String citation() { return "A test regime with a safe harbor of no days"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { return PaperCategory.DISCOVERY; }
    @Override public SourceStatus sourceStatus() { return SourceStatus.SECONDARY_ONLY; }
    @Override public Period safeHarbor() { return Period.ZERO; }
  }

  /** A regime that is a Regime and nothing else: no safe harbor, not Rule 11. */
  public record Plain() implements Regime {
    @Override public String citation() { return "A plain test regime"; }
    @Override public ImproperPurposeScope improperPurposeScope() { return ImproperPurposeScope.ANY; }
    @Override public Set<PaperCategory> excludedCategories() { return Set.of(); }
    @Override public SourceStatus sourceStatus() { return SourceStatus.SECONDARY_ONLY; }
  }
}
