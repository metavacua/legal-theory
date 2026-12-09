package io.github.metavacua.rule11.support;

import java.util.Optional;

import io.github.metavacua.rule11.domain.factual.EvidenceItem;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;

/** A convenience of the tests: an item of evidence as a contention uses it when the contention states no means of derivation for it. */
public final class EvidenceLinks {

  private EvidenceLinks() { }

  public static EvidenceLink of(EvidenceItem item) { return new EvidenceLink(item, Optional.empty()); }
}
