package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_SUPPORT;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;

/**
 * An item of evidence, as the author describes and locates it. Whether it says what the contention says is for a reader to judge; the model records
 * what the item is, where it is, when it was read, and the digest of its content if there is one.
 *
 * @param source where the item is: a path within the repository, a URL, or a content-addressed name
 * @param locator where in the source the evidence is, if the author says; absent when the author does not, and never blank text
 * @param heldInRepository whether the repository holds a copy of the item
 */
@Provision(B_3_SUPPORT)
public record EvidenceItem(EvidenceId id, EvidenceKind kind, Statement description, String source, Optional<String> locator,
                           Optional<LocalDate> retrieved, Optional<Sha256> digest, boolean heldInRepository) {

  public EvidenceItem {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(description, "description");
    Checks.nonBlank(source, "source");
    Objects.requireNonNull(locator, "locator");
    locator.ifPresent(l -> Checks.nonBlank(l, "locator"));
    Objects.requireNonNull(retrieved, "retrieved");
    Objects.requireNonNull(digest, "digest");
  }
}
