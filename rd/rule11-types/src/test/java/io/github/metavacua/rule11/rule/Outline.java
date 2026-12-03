package io.github.metavacua.rule11.rule;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The outline of Rule 11 as the file {@code spec/rule11-outline.tsv} states it. The file is a test resource (the pom puts {@code spec/} on the test
 * classpath), and it is read here without any help from the main code, so a test can compare what the model says with what the file says.
 */
public record Outline(List<OutlineRow> rows) {

  private static final String RESOURCE = "/rule11-outline.tsv";

  public Outline {
    rows = List.copyOf(rows);
  }

  /** Reads the outline from the test classpath. The first line is the header; every other non-blank line is a row of four tab-separated columns. */
  public static Outline load() {
    try (InputStream in = Outline.class.getResourceAsStream(RESOURCE)) {
      if (in == null) throw new IllegalStateException("the test classpath has no " + RESOURCE + " (the pom puts spec/ on it)");
      List<String> lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
      if (lines.isEmpty() || !lines.get(0).equals("id\tdisposition\tphrase\tnote")) throw new IllegalStateException("unexpected header of the outline: " + lines.stream().findFirst().orElse(""));
      List<OutlineRow> rows = new ArrayList<>();
      for (String line : lines.subList(1, lines.size())) {
        if (line.isBlank()) continue;
        String[] c = line.split("\t", -1);
        if (c.length != 4) throw new IllegalStateException("a row of the outline has " + c.length + " columns, not 4: " + line);
        rows.add(new OutlineRow(c[0], Disposition.valueOf(c[1]), c[2], c[3]));
      }
      return new Outline(rows);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** The row with this id, if the outline has one. */
  public Optional<OutlineRow> find(String id) {
    Objects.requireNonNull(id, "id");
    return rows.stream().filter(r -> r.id().equals(id)).findFirst();
  }

  /** The row with this id; throws if the outline has none. */
  public OutlineRow row(String id) {
    return find(id).orElseThrow(() -> new IllegalArgumentException("the outline has no row " + id));
  }

  /** The row of a provision. */
  public OutlineRow row(ProvisionId id) { return row(id.id()); }
}
