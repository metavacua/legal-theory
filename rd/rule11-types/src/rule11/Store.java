package rule11;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import rule11.Rule11.*;

/**
 * Loads a paper from the relational instantiation into the typed Java objects. Every Java constructor
 * re-checks what the database already enforces, so a row set that could not have been built as objects
 * fails here: the two instantiations are checked against each other.
 */
public final class Store {
  private Store() {}

  /** Violations reported by the database's own views (an empty list is a well-formed database). */
  public static List<String> violations(Connection c) throws SQLException {
    List<String> out = new ArrayList<>();
    try (var st = c.createStatement(); ResultSet r = st.executeQuery("SELECT provision, problem, object FROM v_violation")) {
      while (r.next()) out.add(r.getString(1) + ": " + r.getString(2) + " [" + r.getString(3) + "]");
    }
    return out;
  }

  /** Loads the paper as an unsigned paper under its regime. The regime type argument is erased: it is carried as data. */
  public static Paper<? extends Regime, Unsigned> load(Connection c, String paperId) throws SQLException {
    Map<String, Authority> authorities = new HashMap<>();
    try (PreparedStatement ps = c.prepareStatement("SELECT id, kind, citation, url FROM authority");
         ResultSet r = ps.executeQuery()) {
      while (r.next()) authorities.put(r.getString(1), new Authority(r.getString(1), AuthorityKind.valueOf(r.getString(2)), r.getString(3), r.getString(4)));
    }
    Map<String, EvidenceItem> evidence = new HashMap<>();
    try (PreparedStatement ps = c.prepareStatement("SELECT id, kind, description, source, locator, retrieved, sha256, held_in_repository FROM evidence");
         ResultSet r = ps.executeQuery()) {
      while (r.next()) {
        String ret = r.getString(6);
        evidence.put(r.getString(1), new EvidenceItem(r.getString(1), EvidenceKind.valueOf(r.getString(2)), r.getString(3), r.getString(4),
            r.getString(5), ret == null ? null : LocalDate.parse(ret), r.getString(7), r.getInt(8) == 1));
      }
    }

    String regimeId, categoryName, title, court, matter, proponent, date, provenance, purpose, denials, verification, state;
    try (PreparedStatement ps = c.prepareStatement("SELECT regime_id, category, title, court, matter, proponent, doc_date, provenance_note, purpose_text, denials_statement, verification, state FROM paper WHERE id = ?")) {
      ps.setString(1, paperId);
      try (ResultSet r = ps.executeQuery()) {
        if (!r.next()) throw new IllegalArgumentException("no paper " + paperId);
        regimeId = r.getString(1); categoryName = r.getString(2); title = r.getString(3); court = r.getString(4); matter = r.getString(5);
        proponent = r.getString(6); date = r.getString(7); provenance = r.getString(8); purpose = r.getString(9); denials = r.getString(10);
        verification = r.getString(11); state = r.getString(12);
      }
    }
    if (!"UNSIGNED".equals(state)) throw new IllegalStateException("this loader returns unsigned papers; signing is a human act recorded separately");
    if (!"NOT_REQUIRED".equals(verification)) throw new IllegalStateException("verified papers need an affidavit, which this loader does not carry");

    List<LegalContention> legal = new ArrayList<>();
    try (PreparedStatement ps = c.prepareStatement("SELECT id, seq, kind, heading, text FROM legal_contention WHERE paper_id = ? ORDER BY seq")) {
      ps.setString(1, paperId);
      try (ResultSet r = ps.executeQuery()) {
        while (r.next()) {
          String id = r.getString(1); int seq = r.getInt(2); String kind = r.getString(3); String heading = r.getString(4); String text = r.getString(5);
          NonEmpty<Warrant> warrants = NonEmpty.ofList(warrants(c, id, authorities));
          legal.add(switch (kind) {
            case "CLAIM" -> new Claim(id, seq, heading, text, warrants);
            case "DEFENSE" -> new Defense(id, seq, heading, text, warrants);
            default -> new OtherLegalContention(id, seq, heading, text, warrants);
          });
        }
      }
    }

    List<FactualContention> facts = new ArrayList<>();
    try (PreparedStatement ps = c.prepareStatement("SELECT id, seq, topic, text FROM factual_contention WHERE paper_id = ? ORDER BY seq")) {
      ps.setString(1, paperId);
      try (ResultSet r = ps.executeQuery()) {
        while (r.next()) {
          String id = r.getString(1);
          List<EvidenceLink> links = new ArrayList<>();
          try (PreparedStatement e = c.prepareStatement("SELECT evidence_id, derivation FROM fact_evidence WHERE fact_id = ? ORDER BY rowid")) {
            e.setString(1, id);
            try (ResultSet er = e.executeQuery()) { while (er.next()) links.add(new EvidenceLink(evidence.get(er.getString(1)), er.getString(2))); }
          }
          List<Identification> ids = new ArrayList<>();
          try (PreparedStatement e = c.prepareStatement("SELECT what, why_likely, plan, source_ref, source_href FROM identification WHERE fact_id = ? ORDER BY id")) {
            e.setString(1, id);
            try (ResultSet er = e.executeQuery()) { while (er.next()) ids.add(new Identification(er.getString(1), er.getString(2), er.getString(3), er.getString(4), er.getString(5))); }
          }
          FactSupport support = links.isEmpty() ? new Anticipated(NonEmpty.ofList(ids)) : new Evidenced(NonEmpty.ofList(links), ids);
          facts.add(new FactualContention(id, r.getInt(2), r.getString(3), r.getString(4), support));
        }
      }
    }

    List<SupportsEdge> edges = new ArrayList<>();
    try (PreparedStatement ps = c.prepareStatement("SELECT legal_id, fact_id, basis FROM supports_edge ORDER BY legal_id, fact_id");
         ResultSet r = ps.executeQuery()) {
      while (r.next()) edges.add(new SupportsEdge(r.getString(1), r.getString(2), EdgeBasis.valueOf(r.getString(3))));
    }

    Regime regime = switch (regimeId) { case "FRCP 11" -> Rule11.FRCP_11; case "CCP 128.7" -> Rule11.CCP_128_7; default -> throw new IllegalArgumentException("unknown regime " + regimeId); };
    Header header = new Header(paperId, PaperCategory.valueOf(categoryName), title, new Court(court), matter, proponent, LocalDate.parse(date), provenance);
    Body body = new Body(legal, facts, List.of(), denials, edges, new PurposeStatement(purpose), Rule11.NOT_REQUIRED);
    return Paper.draft(regime, header, body);
  }

  private static List<Warrant> warrants(Connection c, String legalId, Map<String, Authority> authorities) throws SQLException {
    List<Warrant> out = new ArrayList<>();
    try (PreparedStatement ps = c.prepareStatement("SELECT id, kind, mode, argument FROM warrant WHERE legal_contention_id = ? ORDER BY id")) {
      ps.setString(1, legalId);
      try (ResultSet r = ps.executeQuery()) {
        while (r.next()) {
          int wid = r.getInt(1);
          List<Authority> auth = new ArrayList<>();
          try (PreparedStatement a = c.prepareStatement("SELECT authority_id FROM warrant_authority WHERE warrant_id = ? ORDER BY rowid")) {
            a.setInt(1, wid);
            try (ResultSet ar = a.executeQuery()) { while (ar.next()) auth.add(authorities.get(ar.getString(1))); }
          }
          if (r.getString(2).equals("EXISTING_LAW")) out.add(new ExistingLaw(NonEmpty.ofList(auth)));
          else out.add(new NonfrivolousArgument(ArgumentMode.valueOf(r.getString(3)), r.getString(4), auth));
        }
      }
    }
    return out;
  }
}
