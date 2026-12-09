package io.github.metavacua.rule11.persistence.sqlite;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One {@link Template} for each table of the schema, valid in the base database: a row that the constraints accept, whatever the views say about the rows
 * around it. The base database has the papers {@code U1} (unsigned, verified, with denials of both bases), {@code S1} (signed, states that it denies nothing)
 * and {@code N1} (the smallest), made by {@link BaseStore}.
 */
final class Templates {

  private static final Map<String, Template> BY_TABLE = new LinkedHashMap<>();

  static {
    add("regime", "id", "'R2'", "improper_purpose_scope", "'ANY'", "safe_harbor_days", "21", "source_status", "'PRIMARY_TEXT'");
    add("regime_excluded_category", "regime_id", "'FRCP 11'", "category", "'PLEADING'");
    add("paper", "id", "'T1'", "regime_id", "'FRCP 11'", "category", "'OTHER_PAPER'", "title", "'a title'", "court", "'a court'", "matter", "'a matter'",
        "proponent", "'a proponent'", "doc_date", "'2000-01-01'", "purpose_text", "'a purpose'", "inquiry_text", "NULL", "denials_statement", "NULL",
        "verification", "'NOT_REQUIRED'", "state", "'UNSIGNED'");
    add("signer", "paper_id", "'U1'", "kind", "'ATTORNEY_OF_RECORD'", "name", "'a name'", "address", "'an address'", "email", "'someone@example.invalid'",
        "telephone", "'+0 000'");
    add("signature", "paper_id", "'N1'", "signed_on", "'2000-01-03'", "content_sha256", "'" + "a".repeat(64) + "'");
    add("affidavit", "paper_id", "'N1'", "declarant", "'a declarant'", "text", "'a declaration'");
    add("authority", "id", "'AU-T1'", "kind", "'STATUTE'", "citation", "'a citation'", "url", "NULL");
    add("evidence", "id", "'EV-T1'", "kind", "'WEB_PAGE'", "description", "'a description'", "source", "'a source'", "locator", "NULL", "retrieved", "NULL",
        "sha256", "NULL", "held_in_repository", "0");
    add("legal_contention", "id", "'N1-L1'", "paper_id", "'N1'", "seq", "1", "kind", "'CLAIM'", "heading", "NULL", "text", "'a contention'");
    alternate("legal_contention", "id", "'N1-L2'", "seq", "2");
    add("warrant", "legal_contention_id", "'U1-L1'", "kind", "'ARGUMENT'", "mode", "'EXTEND'", "argument", "'an argument'");
    add("warrant_authority", "warrant_id", "(SELECT id FROM warrant WHERE legal_contention_id = 'U1-L2')", "authority_id", "'AU-PF1'");
    add("factual_contention", "id", "'N1-F1'", "paper_id", "'N1'", "seq", "1", "text", "'a contention'");
    alternate("factual_contention", "id", "'N1-F2'", "seq", "2");
    add("fact_topic", "fact_id", "'U1-F3'", "topic", "'a topic'");
    add("fact_evidence", "fact_id", "'U1-F3'", "evidence_id", "'EV-PF1'", "derivation", "NULL");
    setup("fact_evidence", "DELETE FROM identification WHERE fact_id = 'U1-F3'");   // a contention has evidence or is identified, not both
    add("identification", "fact_id", "'U1-F3'", "what", "'a thing'", "why_likely", "'a reason'", "plan", "'a plan'", "source_ref", "NULL", "source_href", "NULL");
    setup("identification", "DELETE FROM identification WHERE fact_id = 'U1-F3'");   // the base identifies the contention already, and it is identified once
    add("supports_edge", "legal_id", "'U1-L2'", "fact_id", "'U1-F1'", "basis", "'PROPOSED'");
    add("contention_reference", "paper_id", "'U1'", "from_id", "'U1-F1'", "to_id", "'U1-F3'");   // the base database has F2 and F3 naming F1
    add("denial", "id", "'N1-D1'", "paper_id", "'N1'", "denies", "'a denial'", "basis", "'WARRANTED_ON_EVIDENCE'");
    add("denial_evidence", "denial_id", "'U1-D2'", "evidence_id", "'EV-PF2'", "derivation", "NULL");
    add("denial_identification", "denial_id", "'U1-D1'", "what", "'a thing'");
  }

  private Templates() { }

  /** The template of a table, which every table of the schema has. */
  static Template of(String table) {
    Template template = BY_TABLE.get(table);
    if (template == null) throw new IllegalArgumentException("the schema has a table with no template: " + table);
    return template;
  }

  /** The names of the tables that have a template, in the order they can be filled in. */
  static Iterable<String> tables() {
    return BY_TABLE.keySet();
  }

  private static void add(String table, String... columnsAndLiterals) {
    BY_TABLE.put(table, new Template(table, List.of(), pairs(columnsAndLiterals), Map.of()));
  }

  private static void setup(String table, String... statements) {
    Template template = of(table);
    BY_TABLE.put(table, new Template(table, List.of(statements), template.columns(), template.alternates()));
  }

  private static void alternate(String table, String... columnsAndLiterals) {
    Template template = of(table);
    BY_TABLE.put(table, new Template(table, template.setup(), template.columns(), pairs(columnsAndLiterals)));
  }

  private static Map<String, String> pairs(String... columnsAndLiterals) {
    Map<String, String> pairs = new LinkedHashMap<>();
    for (int i = 0; i < columnsAndLiterals.length; i += 2) pairs.put(columnsAndLiterals[i], columnsAndLiterals[i + 1]);
    return pairs;
  }
}
