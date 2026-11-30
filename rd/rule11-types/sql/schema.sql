-- Relational instantiation of the Rule 11-derived model (SQLite). Comments name the rule phrase each part comes from.
-- Declarative constraints reject malformed rows; violation VIEWS report the structural requirements that a row-by-row
-- constraint cannot express (a non-empty list, an alternative of rows). The loader must find the views empty.
PRAGMA foreign_keys = ON;

-- Regimes are DATA (rows): non-exclusive; Rule 11 is one row.   [t.title; b.1.purpose; c.2.s2.period; d.s1]
CREATE TABLE regime (
  id                     TEXT PRIMARY KEY,
  improper_purpose_scope TEXT NOT NULL CHECK (improper_purpose_scope IN ('ANY', 'PRIMARILY')),
  safe_harbor_days       INTEGER NOT NULL CHECK (safe_harbor_days > 0),
  source_status          TEXT NOT NULL CHECK (source_status IN ('PRIMARY_TEXT', 'SECONDARY_ONLY'))
);
CREATE TABLE regime_excluded_category (                      -- [d.s1] "Inapplicability to Discovery"
  regime_id TEXT NOT NULL REFERENCES regime (id),
  category  TEXT NOT NULL,
  PRIMARY KEY (regime_id, category)
);

CREATE TABLE paper (                                         -- [a.s1.paper; b.lead.presenting]
  id                TEXT PRIMARY KEY,
  regime_id         TEXT NOT NULL REFERENCES regime (id),
  category          TEXT NOT NULL CHECK (category IN ('PLEADING', 'WRITTEN_MOTION', 'OTHER_PAPER', 'DISCLOSURE',
                      'DISCOVERY_REQUEST', 'DISCOVERY_RESPONSE', 'DISCOVERY_OBJECTION', 'DISCOVERY_MOTION')),
  title             TEXT NOT NULL CHECK (length(trim(title)) > 0),
  court             TEXT NOT NULL CHECK (length(trim(court)) > 0),
  matter            TEXT NOT NULL CHECK (length(trim(matter)) > 0),
  proponent         TEXT NOT NULL CHECK (length(trim(proponent)) > 0),
  doc_date          TEXT NOT NULL CHECK (doc_date GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'),
  provenance_note   TEXT NOT NULL DEFAULT '',
  purpose_text      TEXT NOT NULL CHECK (length(trim(purpose_text)) > 0),   -- [b.1.purpose] the signer's declared purpose
  denials_statement TEXT NOT NULL DEFAULT '',                               -- [b.4.denials]
  verification      TEXT NOT NULL DEFAULT 'NOT_REQUIRED' CHECK (verification IN ('NOT_REQUIRED', 'VERIFIED')),  -- [a.s3]
  state             TEXT NOT NULL CHECK (state IN ('UNSIGNED', 'SIGNED'))   -- [a.s4.unsigned; a.s1.signed]
);
CREATE TRIGGER paper_scope BEFORE INSERT ON paper                            -- [d.s1] a discovery paper is outside the regime
WHEN EXISTS (SELECT 1 FROM regime_excluded_category x WHERE x.regime_id = NEW.regime_id AND x.category = NEW.category)
BEGIN SELECT RAISE(ABORT, 'outside the scope of the regime (Rule 11(d))'); END;

CREATE TRIGGER paper_scope_update BEFORE UPDATE OF category, regime_id ON paper
WHEN EXISTS (SELECT 1 FROM regime_excluded_category x WHERE x.regime_id = NEW.regime_id AND x.category = NEW.category)
BEGIN SELECT RAISE(ABORT, 'outside the scope of the regime (Rule 11(d))'); END;

CREATE TABLE signer (                                        -- [a.s1.signed; a.s1.unrep; a.s2]
  id        INTEGER PRIMARY KEY,
  paper_id  TEXT NOT NULL REFERENCES paper (id),
  kind      TEXT NOT NULL CHECK (kind IN ('ATTORNEY_OF_RECORD', 'UNREPRESENTED_PARTY')),
  name      TEXT NOT NULL CHECK (length(trim(name)) > 0),
  address   TEXT NOT NULL CHECK (length(trim(address)) > 0),
  email     TEXT NOT NULL CHECK (length(trim(email)) > 0),
  telephone TEXT NOT NULL CHECK (length(trim(telephone)) > 0)
);
CREATE TABLE signature (                                     -- a human act, recorded
  paper_id       TEXT PRIMARY KEY REFERENCES paper (id),
  signed_on      TEXT NOT NULL CHECK (signed_on GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'),
  content_sha256 TEXT NOT NULL CHECK (length(content_sha256) = 64)
);

CREATE TABLE authority (                                     -- [b.2.existing]
  id       TEXT PRIMARY KEY,
  kind     TEXT NOT NULL CHECK (kind IN ('CONSTITUTION', 'STATUTE', 'RULE', 'CASE', 'SECONDARY')),
  citation TEXT NOT NULL CHECK (length(trim(citation)) > 0),
  url      TEXT
);
CREATE TABLE evidence (                                      -- [b.3.support]
  id                 TEXT PRIMARY KEY,
  kind               TEXT NOT NULL CHECK (kind IN ('WEB_PAGE', 'DOCUMENT_EXCERPTS', 'RECORD_ARCHIVE', 'COMPILED_FINDINGS', 'AUTHOR_POSITION', 'SECONDARY_STATEMENT')),
  description        TEXT NOT NULL CHECK (length(trim(description)) > 0),
  source             TEXT NOT NULL CHECK (length(trim(source)) > 0),
  locator            TEXT NOT NULL DEFAULT '',
  retrieved          TEXT CHECK (retrieved IS NULL OR retrieved GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'),
  sha256             TEXT CHECK (sha256 IS NULL OR length(sha256) = 64),
  held_in_repository INTEGER NOT NULL CHECK (held_in_repository IN (0, 1))
);

CREATE TABLE legal_contention (                              -- [b.2.contentions]
  id       TEXT PRIMARY KEY,
  paper_id TEXT NOT NULL REFERENCES paper (id),
  seq      INTEGER NOT NULL,
  kind     TEXT NOT NULL CHECK (kind IN ('CLAIM', 'DEFENSE', 'OTHER')),
  heading  TEXT NOT NULL DEFAULT '',
  text     TEXT NOT NULL CHECK (length(trim(text)) > 0),
  UNIQUE (paper_id, seq)
);
CREATE TABLE warrant (                                       -- [b.2.existing; b.2.argument; b.2.modes]
  id                  INTEGER PRIMARY KEY,
  legal_contention_id TEXT NOT NULL REFERENCES legal_contention (id),
  kind                TEXT NOT NULL CHECK (kind IN ('EXISTING_LAW', 'ARGUMENT')),
  mode                TEXT CHECK (mode IN ('EXTEND', 'MODIFY', 'REVERSE', 'ESTABLISH_NEW_LAW')),
  argument            TEXT,
  CHECK ((kind = 'EXISTING_LAW' AND mode IS NULL AND argument IS NULL)
      OR (kind = 'ARGUMENT' AND mode IS NOT NULL AND argument IS NOT NULL AND length(trim(argument)) > 0))
);
CREATE TABLE warrant_authority (
  warrant_id   INTEGER NOT NULL REFERENCES warrant (id),
  authority_id TEXT NOT NULL REFERENCES authority (id),
  PRIMARY KEY (warrant_id, authority_id)
);

CREATE TABLE factual_contention (                            -- [b.3.contentions]
  id       TEXT PRIMARY KEY,
  paper_id TEXT NOT NULL REFERENCES paper (id),
  seq      INTEGER NOT NULL,
  topic    TEXT NOT NULL DEFAULT '',
  text     TEXT NOT NULL CHECK (length(trim(text)) > 0),
  UNIQUE (paper_id, seq)
);
CREATE TABLE fact_evidence (                                 -- Evidenced: at least one row per supported contention (see views)
  fact_id     TEXT NOT NULL REFERENCES factual_contention (id),
  evidence_id TEXT NOT NULL REFERENCES evidence (id),
  derivation  TEXT NOT NULL DEFAULT '',
  PRIMARY KEY (fact_id, evidence_id)
);
CREATE TABLE identification (                                -- [b.3.identified; b.3.anticipated] 'specifically so identified'
  id         INTEGER PRIMARY KEY,
  fact_id    TEXT NOT NULL REFERENCES factual_contention (id),
  what       TEXT NOT NULL CHECK (length(trim(what)) > 0),
  why_likely TEXT NOT NULL CHECK (length(trim(why_likely)) > 0),
  plan       TEXT NOT NULL CHECK (length(trim(plan)) > 0),
  source_ref  TEXT NOT NULL DEFAULT '',
  source_href TEXT NOT NULL DEFAULT ''
);
CREATE TABLE supports_edge (                                 -- a model link, not from the rule text
  legal_id TEXT NOT NULL REFERENCES legal_contention (id),
  fact_id  TEXT NOT NULL REFERENCES factual_contention (id),
  basis    TEXT NOT NULL CHECK (basis IN ('SHARED_SOURCE', 'AUTHOR_STATED', 'PROPOSED')),
  PRIMARY KEY (legal_id, fact_id)
);

-- ------------------------------------------------------------------------------------------------
-- Violation views: each returns the rows that break a structural requirement of Rule 11 as modelled.
-- A well-formed database returns no rows from v_violation.
-- ------------------------------------------------------------------------------------------------
CREATE VIEW v_unwarranted_legal AS                           -- (b)(2): a legal contention needs a warrant
SELECT c.id AS object FROM legal_contention c
WHERE NOT EXISTS (SELECT 1 FROM warrant w WHERE w.legal_contention_id = c.id);

CREATE VIEW v_existing_law_without_authority AS              -- (b)(2): 'existing law' needs at least one authority
SELECT w.legal_contention_id AS object FROM warrant w
WHERE w.kind = 'EXISTING_LAW' AND NOT EXISTS (SELECT 1 FROM warrant_authority a WHERE a.warrant_id = w.id);

CREATE VIEW v_unsupported_fact AS                            -- (b)(3): evidentiary support OR specific identification
SELECT f.id AS object FROM factual_contention f
WHERE NOT EXISTS (SELECT 1 FROM fact_evidence e WHERE e.fact_id = f.id)
  AND NOT EXISTS (SELECT 1 FROM identification i WHERE i.fact_id = f.id);

CREATE VIEW v_signed_without_signature AS                    -- (a): a signed paper has a signature and at least one signer
SELECT p.id AS object FROM paper p
WHERE p.state = 'SIGNED'
  AND (NOT EXISTS (SELECT 1 FROM signature s WHERE s.paper_id = p.id) OR NOT EXISTS (SELECT 1 FROM signer g WHERE g.paper_id = p.id));

CREATE VIEW v_violation AS
SELECT '11(b)(2)' AS provision, 'legal contention without a warrant' AS problem, object FROM v_unwarranted_legal
UNION ALL SELECT '11(b)(2)', 'existing-law warrant without an authority', object FROM v_existing_law_without_authority
UNION ALL SELECT '11(b)(3)', 'factual contention with neither evidence nor a specific identification', object FROM v_unsupported_fact
UNION ALL SELECT '11(a)', 'signed paper without a signature or a signer', object FROM v_signed_without_signature;
