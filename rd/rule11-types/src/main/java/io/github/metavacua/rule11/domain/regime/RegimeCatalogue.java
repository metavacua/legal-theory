package io.github.metavacua.rule11.domain.regime;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** The regimes that a store may name, by the id under which it names them. An instance is handed to whatever needs to turn an id back into a regime. */
public final class RegimeCatalogue {

  private final Map<String, Regime> byId;

  private RegimeCatalogue(Map<String, Regime> byId) { this.byId = Map.copyOf(byId); }

  /** The two regimes of this build: Rule 11, and California section 128.7 whose wording is not loaded. */
  public static RegimeCatalogue standard() {
    Map<String, Regime> m = new LinkedHashMap<>();
    m.put("FRCP 11", new Frcp11());
    m.put("CCP 128.7", new Ccp1287());
    return new RegimeCatalogue(m);
  }

  public Optional<Regime> find(String id) { return Optional.ofNullable(byId.get(Objects.requireNonNull(id))); }

  /** The id under which a regime is stored. */
  public String idOf(Regime regime) {
    return byId.entrySet().stream().filter(e -> e.getValue().equals(regime)).map(Map.Entry::getKey).findFirst()
        .orElseThrow(() -> new IllegalArgumentException("a regime that this catalogue does not know: " + regime));
  }
}
