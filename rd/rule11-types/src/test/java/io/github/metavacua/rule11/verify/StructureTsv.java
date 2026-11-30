package io.github.metavacua.rule11.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.github.metavacua.rule11.rule.ProvisionId;

/**
 * Writes the structure that the exporter read as a table, one row for each component of each record, for people and for later checks to read. The
 * columns are the type (the simple name of the record or sealed interface), its kind (node, sentence, group or choice), its level (for a node), the
 * position of the component, the component's name, its Java type as written, its role (child, sentence, group or data), its multiplicity (one,
 * optional, many, one-or-more), and the provisions of the rule that the type's {@code @Provision} names. A choice has a row for each alternative, and
 * the root has a row for each state. After the definitions come the places of the sentences: for each sentence type, each paragraph that can hold it, by
 * which component, and how many times.
 */
final class StructureTsv {

  private static final String HEADER = String.join("\t", "type", "kind", "level", "position", "component", "java_type", "role", "multiplicity", "provisions");

  /** The table, with a header row, tab-separated, one row per line, each line ending in a line feed. */
  String write(Structure structure) {
    List<String> rows = new ArrayList<>();
    rows.add(HEADER);
    for (Definition d : structure.definitions()) {
      switch (d) {
        case Definition.NodeDef n -> {
          componentRows(rows, n.type(), n.kind(), n.level().name().toLowerCase(Locale.ROOT), n.components(), n.provisions());
          if (n.type() == structure.root()) {
            int i = 0;
            for (Structure.RootVariant v : structure.variants()) {
              i++;
              rows.add(row(simple(n.type()), "state", n.level().name().toLowerCase(Locale.ROOT), String.valueOf(i), v.state(), simple(v.argument()), "signature", Multiplicity.ONE.label(), provisions(n.provisions())));
            }
          }
        }
        case Definition.SentenceDef s -> componentRows(rows, s.type(), s.kind(), "", s.components(), s.provisions());
        case Definition.GroupDef g -> componentRows(rows, g.type(), g.kind(), "", g.components(), g.provisions());
        case Definition.ChoiceDef c -> {
          int i = 0;
          for (Class<?> alternative : c.alternatives()) {
            i++;
            rows.add(row(simple(c.type()), c.kind().label(), "", String.valueOf(i), "", simple(alternative), "alternative", "alternative", provisions(c.provisions())));
          }
        }
      }
    }
    placeRows(structure, rows);
    return String.join("\n", rows) + "\n";
  }

  private static void componentRows(List<String> rows, Class<?> type, Kind kind, String level, List<Definition.Component> components, List<ProvisionId> provisions) {
    if (components.isEmpty()) rows.add(row(simple(type), kind.label(), level, "", "", "", "empty", "", provisions(provisions)));
    for (Definition.Component c : components) {
      rows.add(row(simple(type), kind.label(), level, String.valueOf(c.position()), c.name(), c.javaType(), c.role().label(), c.multiplicity().label(), provisions(provisions)));
    }
  }

  /** For each sentence type, in the order of the walk: each paragraph that can hold it, through which component, and how many times it can occur there. */
  private static void placeRows(Structure structure, List<String> rows) {
    for (Definition.SentenceDef s : structure.sentences()) {
      for (Definition.NodeDef paragraph : structure.nodes()) {
        for (Definition.Component c : paragraph.components()) {
          if (c.role() == Role.DATA) continue;
          Map<Class<?>, Multiplicity> reached = structure.reach(c.shape(), Kind.SENTENCE);
          Multiplicity m = reached.get(s.type());
          if (m != null) rows.add(row(simple(s.type()), "place", "paragraph", String.valueOf(c.position()), c.name(), simple(paragraph.type()), "sentence", m.label(), ""));
        }
      }
    }
  }

  private static String provisions(List<ProvisionId> ids) {
    List<String> out = new ArrayList<>();
    for (ProvisionId p : ids) out.add(p.id());
    return String.join(";", out);
  }

  private static String simple(Class<?> type) { return RelaxNgWriter.defineName(type); }

  private static String row(String... cells) { return String.join("\t", cells); }
}
