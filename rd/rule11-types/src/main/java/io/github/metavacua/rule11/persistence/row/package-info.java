/**
 * The pure half of persistence: one record for each table of {@code sql/schema.sql}, the {@link io.github.metavacua.rule11.persistence.row.PaperRows rows of a
 * paper}, and the two mappers between rows and the model, {@link io.github.metavacua.rule11.persistence.row.RowsToPaper} (every object made through its public
 * constructor, so every invariant of the model is checked on the way in) and {@link io.github.metavacua.rule11.persistence.row.PaperToRows} (what the store
 * cannot hold is refused, never changed). Nothing here imports {@code java.sql} or JDBI; it imports the model and nothing above it.
 */
package io.github.metavacua.rule11.persistence.row;
