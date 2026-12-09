package io.github.metavacua.rule11.shared;

/**
 * The identity of one thing of the model: a paper, a legal contention, a factual contention, a denial, an authority or an item of evidence. Each is a record of its own, so
 * that one kind of identity cannot be taken for another, and each is an identifier ({@link Checks#identifier}). A part of a document that says where its text comes from names
 * the thing by this interface, and not by any object whose {@code toString} looks like an identity.
 */
public interface Id {

  /** The identifier: letters, digits, '.', '_' and '-', starting with a letter or digit. */
  String value();
}
