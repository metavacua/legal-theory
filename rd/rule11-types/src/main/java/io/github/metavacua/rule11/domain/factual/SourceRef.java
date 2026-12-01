package io.github.metavacua.rule11.domain.factual;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.shared.Checks;

/** Where an identification is made: a label such as "position 6", and the link to the file it is in if there is one: a link of the data, from the root of the repository, or a URL. */
public record SourceRef(String label, Optional<URI> href) {

  public SourceRef {
    Checks.nonBlank(label, "label");
    Objects.requireNonNull(href, "href");
    href.ifPresent(h -> Checks.link(h, "href"));
  }
}
