package io.github.metavacua.rule11.domain.regime;

import static io.github.metavacua.rule11.rule.ProvisionId.T_TITLE;

import io.github.metavacua.rule11.rule.Provision;

/**
 * A regime whose papers have the structure and the words of Federal Rule of Civil Procedure 11. The document of a paper is composed from the
 * words of the rule, so only a paper under a {@code Rule11} regime has one: a paper under a regime whose text has not been read cannot be given
 * a document, and the compiler says so.
 *
 * <p>It says that the wording is loaded and nothing else. Whether the regime has a safe harbor is for {@link HasSafeHarbor}, a capability of its own that a
 * {@code Rule11} may have or lack, and whether another regime binds the same paper is for the types that implement both ({@link Frcp11AndCcp1287}).
 */
@Provision(T_TITLE)
public interface Rule11 extends Regime {
}
