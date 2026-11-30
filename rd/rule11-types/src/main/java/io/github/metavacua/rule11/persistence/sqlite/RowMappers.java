package io.github.metavacua.rule11.persistence.sqlite;

import org.jdbi.v3.core.mapper.RowMapper;
import org.jdbi.v3.core.mapper.reflect.ConstructorMapper;

import io.github.metavacua.rule11.persistence.row.CorruptStoreException;

/** The mapping of a database row to its row record, by the names of the columns. */
final class RowMappers {

  private RowMappers() { }

  /**
   * Maps each row of a query to the record {@code row}, by column name. A row record does not hold null, so a null in a column that the schema declares NOT NULL
   * (which a database that was made by another schema can hold) fails here, and says which record and which column, instead of as a bare NullPointerException.
   */
  static <T> RowMapper<T> to(Class<T> row) {
    RowMapper<T> mapper = ConstructorMapper.of(row);
    return (resultSet, context) -> {
      try {
        return mapper.map(resultSet, context);
      } catch (NullPointerException e) {
        throw new CorruptStoreException("a row that is read as a " + row.getSimpleName() + " has no value for '" + e.getMessage() + "', which the schema does not let it lack", e);
      }
    };
  }
}
