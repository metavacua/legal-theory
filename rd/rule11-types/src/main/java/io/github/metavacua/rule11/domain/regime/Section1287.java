package io.github.metavacua.rule11.domain.regime;

/**
 * A regime under which California Code of Civil Procedure section 128.7 binds a paper. Like {@link Rule11} it says that a paper is bound, and nothing about
 * what else the regime can do: that is for the capability interfaces ({@link HasSafeHarbor}). A paper may be bound by this regime and by {@link Rule11} at
 * once, by a type that implements both ({@link Frcp11AndCcp1287}), and a method that needs both says so: {@code <R extends Rule11 & Section1287>}.
 *
 * <p>The text of the statute is not in this repository, so nothing about it is read from the statute: see {@link Ccp1287}.
 */
public interface Section1287 extends Regime {
}
