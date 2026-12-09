package io.github.metavacua.rule11.domain.regime;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The regimes that a store may name, by the id under which it names them. An instance is handed to whatever needs to turn an id back into a regime. A
 * catalogue is made from any map of ids to regimes, so a store can name any regime; {@link #standard()} is the one of this build.
 */
public final class RegimeCatalogue {

  private final Map<String, Regime> byId;
  private final Map<Regime, String> byRegime;

  private RegimeCatalogue(Map<String, Regime> byId) {
    this.byId = byId;
    this.byRegime = byId.entrySet().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getValue, Map.Entry::getKey, (first, second) -> {
      throw new IllegalArgumentException("two ids name one regime: '" + first + "' and '" + second + "'");
    }));
  }

  /** A catalogue of these regimes, each under its id. An id names one regime, and a regime has one id. */
  public static RegimeCatalogue of(Map<String, Regime> regimes) {
    Objects.requireNonNull(regimes, "regimes");
    return new RegimeCatalogue(Map.copyOf(regimes));
  }

  /** The regimes of this build: Rule 11, California section 128.7 whose wording is not loaded, and the regime of a paper that both bind. */
  public static RegimeCatalogue standard() {
    return of(Map.of("FRCP 11", new Frcp11(), "CCP 128.7", new Ccp1287(), "FRCP 11 + CCP 128.7", new Frcp11AndCcp1287()));
  }

  public Optional<Regime> find(String id) { return Optional.ofNullable(byId.get(Objects.requireNonNull(id, "id"))); }

  /** The id under which a regime is stored. */
  public String idOf(Regime regime) {
    return Optional.ofNullable(byRegime.get(Objects.requireNonNull(regime, "regime")))
        .orElseThrow(() -> new IllegalArgumentException("a regime that this catalogue does not know: " + regime));
  }
}
