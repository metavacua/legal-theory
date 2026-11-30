/**
 * The SQLite adapter of {@link io.github.metavacua.rule11.domain.paper.PaperRepository}: the only package of the project that imports {@code java.sql} and
 * JDBI. It reads and writes the row records of {@code persistence.row} and leaves every decision about what a paper is to the model's constructors.
 */
package io.github.metavacua.rule11.persistence.sqlite;
