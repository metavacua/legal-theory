package io.github.metavacua.rule11.domain.paper;

/** How a link between a legal contention and a factual one was established. This vocabulary belongs to the model; the rule does not have it. */
public enum LinkBasis {
  /** The two contentions cite a common source: a mechanical test. */
  SHARED_SOURCE,
  /** The author stated the link. */
  AUTHOR_STATED,
  /** The link was proposed and awaits the author's confirmation. */
  PROPOSED
}
