package io.github.metavacua.rule11.domain.legal;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_CONTENTIONS;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Statement;

/**
 * A claim, a defense or another legal contention, with at least one warrant. Rule 11(b)(2): such contentions "are warranted by existing law
 * or by a nonfrivolous argument". A contention with no warrant cannot be built.
 *
 * @param number its number in the paper, which other contentions' texts may refer to
 * @param heading a short statement of the contention, if the author gave one
 */
@Provision(B_2_CONTENTIONS)
public record LegalContention(ContentionId id, int number, ContentionKind kind, Optional<Statement> heading, Statement text, List<Warrant> warrants) {

  public LegalContention {
    Objects.requireNonNull(id, "id");
    if (number < 1) throw new IllegalArgumentException("a contention is numbered from 1: " + number);
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(heading, "heading");
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(warrants, "warrants");
    warrants = List.copyOf(warrants);
    if (warrants.isEmpty()) throw new IllegalArgumentException("a legal contention has at least one warrant (Rule 11(b)(2))");
  }
}
