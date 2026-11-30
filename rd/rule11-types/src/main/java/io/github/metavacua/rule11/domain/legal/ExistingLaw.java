package io.github.metavacua.rule11.domain.legal;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_EXISTING;

import java.util.List;
import java.util.Objects;

import io.github.metavacua.rule11.rule.Provision;

/** Warranted by existing law: at least one authority says what the law is. */
@Provision(B_2_EXISTING)
public record ExistingLaw(List<Authority> authorities) implements Warrant {

  public ExistingLaw {
    Objects.requireNonNull(authorities, "authorities");
    authorities = List.copyOf(authorities);
    if (authorities.isEmpty()) throw new IllegalArgumentException("a warrant of existing law cites at least one authority");
  }
}
