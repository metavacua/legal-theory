package io.github.metavacua.rule11.document.representations;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.document.Clause;
import io.github.metavacua.rule11.document.Content;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.rule.NotInRule;

/**
 * The means by which an item of evidence yields the figures that a contention states (a query, as the author wrote it), kept exactly as the author wrote it: the
 * author's own lead-in ("Query:") and then the queries, each on a line of its own. It has no label of the rule's and no full stop, since it is text to be copied and
 * run and a full stop would be part of it. A renderer shows it as code (preformatted text).
 */
@NotInRule("The rule asks for evidentiary support and does not ask for the means by which a figure in a contention is derived from the evidence; a reader who weighs the "
    + "support needs the means (a query that can be run), so the paper states it as the author wrote it.")
public record DerivationSentence(Content derivation) implements Sentence {

  public DerivationSentence {
    Objects.requireNonNull(derivation, "derivation");
  }

  @Override public List<Clause> clauses() { return List.of(Clause.of(derivation)); }
}
