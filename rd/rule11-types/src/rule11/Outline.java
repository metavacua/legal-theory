package rule11;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** The machine-readable outline of Rule 11: every clause and phrase, verbatim (verified by tools/check_outline.py). */
public final class Outline {
  public record Row(String id, String disposition, String phrase, String note) {}

  private static final Map<String, Row> ROWS = load();

  private Outline() {}

  private static Map<String, Row> load() {
    try (InputStream in = Outline.class.getResourceAsStream("/rule11-outline.tsv")) {
      if (in == null) throw new IllegalStateException("rule11-outline.tsv is not on the class path");
      String[] lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R");
      Map<String, Row> m = new LinkedHashMap<>();
      for (int i = 1; i < lines.length; i++) {
        if (lines[i].isBlank()) continue;
        String[] c = lines[i].split("\t", -1);
        m.put(c[0], new Row(c[0], c[1], c[2], c.length > 3 ? c[3] : ""));
      }
      return m;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public static Collection<Row> rows() { return ROWS.values(); }

  public static boolean has(String id) { return ROWS.containsKey(id); }

  public static Row row(String id) {
    Row r = ROWS.get(id);
    if (r == null) throw new IllegalArgumentException("unknown provision id " + id);
    return r;
  }

  public static String phrase(String id) { return row(id).phrase(); }

  /** The wording of Rule 11(b), assembled from verified phrases in the order and with the dashes of the rule text. */
  public static Rule11.Wording frcp11Wording() {
    String lead = phrase("b.lead.presenting") + "—" + phrase("b.lead.acts") + "—" + phrase("b.lead.certifier") + " "
        + phrase("b.lead.standard") + " " + phrase("b.lead.inquiry");
    String purpose = phrase("b.1.purpose") + " " + phrase("b.1.examples");
    String legal = phrase("b.2.contentions") + " " + phrase("b.2.existing") + " " + phrase("b.2.argument") + " " + phrase("b.2.modes");
    String factual = phrase("b.3.contentions") + " " + phrase("b.3.support") + " " + phrase("b.3.identified") + " " + phrase("b.3.anticipated");
    String denials = phrase("b.4.denials") + " " + phrase("b.4.warranted") + " " + phrase("b.4.identified") + " " + phrase("b.4.belief");
    return new Rule11.Wording(lead, purpose, legal, factual, denials);
  }
}
