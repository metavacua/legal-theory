/**
 * The SQLite adapter of {@link io.github.metavacua.rule11.domain.paper.PaperRepository}: the only package of the project that imports {@code java.sql} and
 * {@code javax.sql}, and it imports nothing else that is not the JDK's. It reads and writes the row records of {@code persistence.row} with plain JDBC, and
 * leaves every decision about what a paper is to the model's constructors. The SQLite driver is needed at run time only: {@code DriverManager} loads it.
 */
package io.github.metavacua.rule11.persistence.sqlite;
