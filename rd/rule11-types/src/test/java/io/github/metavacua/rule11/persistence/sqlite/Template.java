package io.github.metavacua.rule11.persistence.sqlite;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * A row that the base database accepts, for one table: each column with the SQL literal it holds. A test that wants to show that a constraint refuses a
 * row changes one literal of a row that is accepted, so that the refusal can only be that constraint's.
 *
 * @param setup statements that make the base database accept the row, for a row that the base database has no free place for: the row of a contention that has
 *     evidence, or has an identification, cannot be added for a contention that has the other, so the template first takes the other away
 * @param alternates for a column that is part of a key, another literal that is also valid, so that a copy of the row can differ in that key and agree in another
 */
record Template(String table, List<String> setup, Map<String, String> columns, Map<String, String> alternates) {

  Template {
    Objects.requireNonNull(table, "table");
    setup = List.copyOf(setup);
    columns = Collections.unmodifiableMap(new LinkedHashMap<>(columns));
    alternates = Collections.unmodifiableMap(new LinkedHashMap<>(alternates));
  }

  /** The setup, then an {@code INSERT} of the row as it is. */
  String[] statements() {
    return statements(Map.of());
  }

  /** The setup, then an {@code INSERT} of the row with some of its literals replaced. */
  String[] statements(Map<String, String> replaced) {
    List<String> all = new java.util.ArrayList<>(setup);
    all.add(insert(replaced));
    return all.toArray(String[]::new);
  }

  /** An {@code INSERT} of the row as it is. */
  String insert() {
    return insert(Map.of());
  }

  /** An {@code INSERT} of the row with some of its literals replaced. A column the row does not have is a mistake in the test, not a defect. */
  String insert(Map<String, String> replaced) {
    for (String column : replaced.keySet())
      if (!columns.containsKey(column)) throw new IllegalArgumentException(table + " has no column " + column + " in its template");
    List<String> names = List.copyOf(columns.keySet());
    return "INSERT INTO " + table + " (" + String.join(", ", names) + ") VALUES ("
        + names.stream().map(name -> replaced.getOrDefault(name, columns.get(name))).collect(Collectors.joining(", ")) + ")";
  }

  /** The same row with another literal in one column. */
  Template with(String column, String literal) {
    Map<String, String> changed = new LinkedHashMap<>(columns);
    if (changed.replace(column, literal) == null) throw new IllegalArgumentException(table + " has no column " + column + " in its template");
    return new Template(table, setup, changed, alternates);
  }
}
