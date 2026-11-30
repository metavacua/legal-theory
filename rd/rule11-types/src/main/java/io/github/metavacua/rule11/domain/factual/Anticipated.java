package io.github.metavacua.rule11.domain.factual;

import static io.github.metavacua.rule11.rule.ProvisionId.B_3_ANTICIPATED;
import static io.github.metavacua.rule11.rule.ProvisionId.B_3_IDENTIFIED;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.rule.Provision;

/** The contention will likely have evidentiary support after further investigation or discovery, and is specifically so identified: at least one identification. */
@Provision({B_3_IDENTIFIED, B_3_ANTICIPATED})
public record Anticipated(List<Identification> identifications, Optional<SourceRef> source) implements FactSupport {

  public Anticipated {
    Objects.requireNonNull(identifications, "identifications");
    identifications = List.copyOf(identifications);
    if (identifications.isEmpty()) throw new IllegalArgumentException("a factual contention that will likely have support is specifically so identified at least once");
    Objects.requireNonNull(source, "source");
  }
}
