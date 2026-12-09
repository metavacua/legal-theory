package io.github.metavacua.rule11.domain.legal;

import static io.github.metavacua.rule11.rule.ProvisionId.B_2_EXISTING;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.rule.Provision;
import io.github.metavacua.rule11.shared.Checks;

/**
 * A legal authority, as the author cites it. Whether it is good law, or says what is claimed, is not recorded: that is for a reader to judge.
 *
 * @param url where the authority is, if the author gives a place: a link, which is never empty
 */
@Provision(B_2_EXISTING)
public record Authority(AuthorityId id, AuthorityKind kind, String citation, Optional<URI> url) {

  public Authority {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(kind, "kind");
    Checks.nonBlank(citation, "citation");
    Objects.requireNonNull(url, "url");
    url.ifPresent(u -> Checks.link(u, "url"));
  }
}
