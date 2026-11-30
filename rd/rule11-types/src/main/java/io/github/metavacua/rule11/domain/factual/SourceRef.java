package io.github.metavacua.rule11.domain.factual;

import java.util.Objects;
import java.util.Optional;

import io.github.metavacua.rule11.shared.Checks;

/** Where an identification is made: a label such as "position 6", and the file it is in if there is one (never blank text). */
public record SourceRef(String label, Optional<String> href) {

  public SourceRef {
    Checks.nonBlank(label, "label");
    Objects.requireNonNull(href, "href");
    href.ifPresent(h -> Checks.nonBlank(h, "href"));
  }
}
