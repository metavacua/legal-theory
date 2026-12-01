-- Relational instantiation of the Rule 11-derived model (SQLite). Comments name the rule phrase each part comes from.
-- Declarative constraints reject malformed rows; violation VIEWS report the structural requirements that a row-by-row
-- constraint cannot express (a non-empty list, exactly one of several alternatives). A well-formed database has an empty v_violation.
--
-- Conventions that tools/lift.py and the adapter persistence.sqlite rely on:
--  * a value that may be absent is NULL, and a text column that may be absent holds NULL or text that is not blank (CHECK (x IS NULL OR
--    length(trim(x)) > 0)); no column holds the empty string or a sentinel text for absent, and the model holds an absent value as Optional;
--  * rows that have an order are read in the order of their rowid, which is the order they were inserted in;
--  * the discriminator columns (state, verification, kind, basis, mode) hold the names of the alternatives of the model, one of
--    its records or enum constants each. An alternative is a record, so the columns that belong to one alternative only are NULL
--    for the others, and a row set that does not have exactly one alternative's rows is reported by a view.
--
-- SQLite traps this file guards against: a CHECK that evaluates to NULL passes (so every CHECK is NULL-safe: NOT NULL columns,
-- IS instead of =, IS NULL OR ...); a TEXT PRIMARY KEY accepts NULL unless NOT NULL is declared; an INTEGER column accepts text
-- and 1.5 (so typeof() is checked); date() normalises 2000-02-30 to 2000-03-01 (so a date is checked by date(x) IS x);
-- trim() trims spaces only; foreign keys are off unless each connection asks (the adapter does; the PRAGMA below is for the
-- connection that runs this script); ':memory:' is a different database per connection.
PRAGMA foreign_keys = ON;

-- Regimes are DATA (rows): non-exclusive; Rule 11 is one row, and so is a regime that binds a paper with another.   [t.title; b.1.purpose; c.2.s2.period; d.s1]
CREATE TABLE regime (
  id                     TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0),
  improper_purpose_scope TEXT NOT NULL CHECK (improper_purpose_scope IN ('ANY', 'PRIMARILY')),
  safe_harbor_days       INTEGER CHECK (safe_harbor_days IS NULL OR (typeof(safe_harbor_days) = 'integer' AND safe_harbor_days > 0)),   -- NULL: the regime has no safe harbor (it is not a HasSafeHarbor)
  source_status          TEXT NOT NULL CHECK (source_status IN ('PRIMARY_TEXT', 'SECONDARY_ONLY'))
);
CREATE TABLE regime_excluded_category (                      -- [d.s1] "Inapplicability to Discovery"
  regime_id TEXT NOT NULL REFERENCES regime (id),
  category  TEXT NOT NULL CHECK (category IN ('PLEADING', 'WRITTEN_MOTION', 'OTHER_PAPER', 'DISCLOSURE',
                      'DISCOVERY_REQUEST', 'DISCOVERY_RESPONSE', 'DISCOVERY_OBJECTION', 'DISCOVERY_MOTION')),
  PRIMARY KEY (regime_id, category)
);

CREATE TABLE paper (                                         -- [a.s1.paper; b.lead.presenting]
  id                TEXT NOT NULL PRIMARY KEY CHECK (id GLOB '[A-Za-z0-9]*' AND id NOT GLOB '*[^A-Za-z0-9._-]*'),
  regime_id         TEXT NOT NULL REFERENCES regime (id),
  category          TEXT NOT NULL CHECK (category IN ('PLEADING', 'WRITTEN_MOTION', 'OTHER_PAPER', 'DISCLOSURE',
                      'DISCOVERY_REQUEST', 'DISCOVERY_RESPONSE', 'DISCOVERY_OBJECTION', 'DISCOVERY_MOTION')),
  title             TEXT NOT NULL CHECK (length(trim(title)) > 0),
  court             TEXT CHECK (court IS NULL OR length(trim(court)) > 0),   -- [b.lead.presenting] the court the paper is presented to; NULL: the paper names none
  matter            TEXT NOT NULL CHECK (length(trim(matter)) > 0),
  proponent         TEXT NOT NULL CHECK (length(trim(proponent)) > 0),
  doc_date          TEXT NOT NULL CHECK (date(doc_date) IS doc_date),
  purpose_text      TEXT NOT NULL CHECK (length(trim(purpose_text)) > 0),   -- [b.1.purpose] the signer's declared purpose
  inquiry_text      TEXT CHECK (inquiry_text IS NULL OR length(trim(inquiry_text)) > 0),   -- [b.lead.inquiry] the signer's own account of the inquiry made; NULL: the signer gives none
  denials_statement TEXT CHECK (denials_statement IS NULL OR length(trim(denials_statement)) > 0),
                                                                            -- [b.4.denials] not NULL: the paper states that it denies none (Denials.NoneStated);
                                                                            -- NULL with no denial rows: it says nothing about denials (Denials.None);
                                                                            -- denial rows: Denials.Some (a statement and rows together are reported by a view)
  verification      TEXT NOT NULL DEFAULT 'NOT_REQUIRED' CHECK (verification IN ('NOT_REQUIRED', 'VERIFIED')),  -- [a.s3] VERIFIED has an affidavit row
  state             TEXT NOT NULL CHECK (state IN ('UNSIGNED', 'SIGNED')),  -- [a.s4.unsigned; a.s1.signed] SIGNED has a signature row and a signer row
  CHECK (id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3', 'b_3_supported', 'b_3_identified', 'b_4', 'b_4_warranted', 'b_4_identified', 'b_4_none')
        AND NOT (id GLOB 'a_signer_[0-9]*' AND id NOT GLOB 'a_signer_*[^0-9]*'))   -- the id of the document of the paper: not an id that the structure of a document gives a node of its own (shared.StructureId)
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
  paper_id       TEXT NOT NULL PRIMARY KEY REFERENCES paper (id),
  signed_on      TEXT NOT NULL CHECK (date(signed_on) IS signed_on),
  content_sha256 TEXT NOT NULL CHECK (length(content_sha256) = 64 AND content_sha256 NOT GLOB '*[^0-9a-f]*')
);
CREATE TABLE affidavit (                                     -- [a.s3] "verified or accompanied by an affidavit": one row for a VERIFIED paper
  paper_id  TEXT NOT NULL PRIMARY KEY REFERENCES paper (id),
  declarant TEXT NOT NULL CHECK (length(trim(declarant)) > 0),
  text      TEXT NOT NULL CHECK (length(trim(text)) > 0)
);

CREATE TABLE authority (                                     -- [b.2.existing] one row per authority id, shared by every paper that cites it
  id       TEXT NOT NULL PRIMARY KEY CHECK (id GLOB '[A-Za-z0-9]*' AND id NOT GLOB '*[^A-Za-z0-9._-]*'),
  kind     TEXT NOT NULL CHECK (kind IN ('CONSTITUTION', 'STATUTE', 'RULE', 'CASE', 'SECONDARY')),
  citation TEXT NOT NULL CHECK (length(trim(citation)) > 0),
  url      TEXT CHECK (url IS NULL OR length(trim(url)) > 0)            -- a link, as text (the adapter reads it as a java.net.URI); NULL: the author gives no place
);
CREATE TABLE evidence (                                      -- [b.3.support] one row per evidence id, shared by every paper and contention that cites it
  id                 TEXT NOT NULL PRIMARY KEY CHECK (id GLOB '[A-Za-z0-9]*' AND id NOT GLOB '*[^A-Za-z0-9._-]*'),
  kind               TEXT NOT NULL CHECK (kind IN ('WEB_PAGE', 'DOCUMENT_EXCERPTS', 'RECORD_ARCHIVE', 'COMPILED_FINDINGS', 'AUTHOR_POSITION', 'SECONDARY_STATEMENT')),
  description        TEXT NOT NULL CHECK (length(trim(description)) > 0),
  source             TEXT NOT NULL CHECK (length(trim(source)) > 0),            -- a link, as text (the adapter reads it as a java.net.URI): a path from the root of the repository, a URL, or a content address (ni:)
  locator            TEXT CHECK (locator IS NULL OR length(trim(locator)) > 0),
  retrieved          TEXT CHECK (retrieved IS NULL OR date(retrieved) IS retrieved),
  sha256             TEXT CHECK (sha256 IS NULL OR (length(sha256) = 64 AND sha256 NOT GLOB '*[^0-9a-f]*')),
  held_in_repository INTEGER NOT NULL CHECK (held_in_repository IN (0, 1))
);

CREATE TABLE legal_contention (                              -- [b.2.contentions]
  id       TEXT NOT NULL PRIMARY KEY CHECK (id GLOB '[A-Za-z0-9]*' AND id NOT GLOB '*[^A-Za-z0-9._-]*'),
  paper_id TEXT NOT NULL REFERENCES paper (id),
  seq      INTEGER NOT NULL CHECK (typeof(seq) = 'integer' AND seq >= 1),
  kind     TEXT NOT NULL CHECK (kind IN ('CLAIM', 'DEFENSE', 'OTHER')),
  heading  TEXT CHECK (heading IS NULL OR length(trim(heading)) > 0),
  text     TEXT NOT NULL CHECK (length(trim(text)) > 0),
  UNIQUE (paper_id, seq),
  CHECK (id <> paper_id),                                    -- the document has a node for the paper and one for each contention, and a node has one id
  CHECK (id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3', 'b_3_supported', 'b_3_identified', 'b_4', 'b_4_warranted', 'b_4_identified', 'b_4_none')
        AND NOT (id GLOB 'a_signer_[0-9]*' AND id NOT GLOB 'a_signer_*[^0-9]*'))   -- nor is it an id that the structure of a document gives a node of its own (shared.StructureId)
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
CREATE TABLE warrant_authority (                             -- the authorities of an existing-law warrant, the anchors of an argument
  warrant_id   INTEGER NOT NULL REFERENCES warrant (id),
  authority_id TEXT NOT NULL REFERENCES authority (id),
  PRIMARY KEY (warrant_id, authority_id)
);

CREATE TABLE factual_contention (                            -- [b.3.contentions]
  id       TEXT NOT NULL PRIMARY KEY CHECK (id GLOB '[A-Za-z0-9]*' AND id NOT GLOB '*[^A-Za-z0-9._-]*'),
  paper_id TEXT NOT NULL REFERENCES paper (id),
  seq      INTEGER NOT NULL CHECK (typeof(seq) = 'integer' AND seq >= 1),
  text     TEXT NOT NULL CHECK (length(trim(text)) > 0),
  UNIQUE (paper_id, seq),
  CHECK (id <> paper_id),                                    -- as for a legal contention
  CHECK (id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3', 'b_3_supported', 'b_3_identified', 'b_4', 'b_4_warranted', 'b_4_identified', 'b_4_none')
        AND NOT (id GLOB 'a_signer_[0-9]*' AND id NOT GLOB 'a_signer_*[^0-9]*'))   -- as for a legal contention
);
CREATE TABLE fact_topic (                                    -- a topic that a factual contention carries, by which a selection of the paper is made (FactualContention.topics); the rule does not have them
  fact_id TEXT NOT NULL REFERENCES factual_contention (id),
  topic   TEXT NOT NULL CHECK (length(trim(topic)) > 0),
  PRIMARY KEY (fact_id, topic)
);
CREATE TABLE fact_evidence (                                 -- Evidenced: at least one row per supported contention (see views)
  fact_id     TEXT NOT NULL REFERENCES factual_contention (id),
  evidence_id TEXT NOT NULL REFERENCES evidence (id),
  derivation  TEXT CHECK (derivation IS NULL OR length(trim(derivation)) > 0),
  PRIMARY KEY (fact_id, evidence_id)
);
CREATE TABLE identification (                                -- [b.3.identified; b.3.anticipated] 'specifically so identified': one row for each contention that is (Anticipated), which is the identification itself
  fact_id     TEXT NOT NULL PRIMARY KEY REFERENCES factual_contention (id),
  what        TEXT CHECK (what IS NULL OR length(trim(what)) > 0),                 -- NULL: the contention's own text says what is identified, and the signer says nothing more (Anticipated.what is empty)
  why_likely  TEXT CHECK (why_likely IS NULL OR length(trim(why_likely)) > 0),     -- NULL: the signer does not state it (Anticipated.whyLikely is empty)
  plan        TEXT CHECK (plan IS NULL OR length(trim(plan)) > 0),                 -- NULL: the signer does not state it (Anticipated.plan is empty)
  source_ref  TEXT CHECK (source_ref IS NULL OR length(trim(source_ref)) > 0),
  source_href TEXT CHECK (source_href IS NULL OR length(trim(source_href)) > 0),   -- a link, as text, with the base of every link of the data: the root of the repository
  CHECK (source_href IS NULL OR source_ref IS NOT NULL)            -- a link needs the label of the source it links to
);
-- A factual contention has evidentiary support or is specifically so identified, and not both (FactSupport is Evidenced or Anticipated): each table refuses the rows of a contention that the other has.
CREATE TRIGGER identification_not_evidenced BEFORE INSERT ON identification
WHEN EXISTS (SELECT 1 FROM fact_evidence e WHERE e.fact_id = NEW.fact_id)
BEGIN SELECT RAISE(ABORT, 'a factual contention that has evidentiary support is not also specifically so identified'); END;

CREATE TRIGGER identification_not_evidenced_update BEFORE UPDATE OF fact_id ON identification
WHEN EXISTS (SELECT 1 FROM fact_evidence e WHERE e.fact_id = NEW.fact_id)
BEGIN SELECT RAISE(ABORT, 'a factual contention that has evidentiary support is not also specifically so identified'); END;

CREATE TRIGGER evidence_not_identified BEFORE INSERT ON fact_evidence
WHEN EXISTS (SELECT 1 FROM identification i WHERE i.fact_id = NEW.fact_id)
BEGIN SELECT RAISE(ABORT, 'a factual contention that is specifically so identified does not also have evidentiary support'); END;

CREATE TRIGGER evidence_not_identified_update BEFORE UPDATE OF fact_id ON fact_evidence
WHEN EXISTS (SELECT 1 FROM identification i WHERE i.fact_id = NEW.fact_id)
BEGIN SELECT RAISE(ABORT, 'a factual contention that is specifically so identified does not also have evidentiary support'); END;
CREATE TABLE supports_edge (                                 -- a model link, not from the rule text
  legal_id TEXT NOT NULL REFERENCES legal_contention (id),
  fact_id  TEXT NOT NULL REFERENCES factual_contention (id),
  basis    TEXT NOT NULL CHECK (basis IN ('SHARED_SOURCE', 'AUTHOR_STATED', 'PROPOSED')),
  PRIMARY KEY (legal_id, fact_id)
);
CREATE TRIGGER supports_edge_same_paper BEFORE INSERT ON supports_edge   -- the model: a link refers to contentions that the paper has
WHEN EXISTS (SELECT 1 FROM legal_contention l, factual_contention f WHERE l.id = NEW.legal_id AND f.id = NEW.fact_id AND l.paper_id <> f.paper_id)
BEGIN SELECT RAISE(ABORT, 'a link joins contentions of two papers'); END;

CREATE TRIGGER supports_edge_same_paper_update BEFORE UPDATE OF legal_id, fact_id ON supports_edge
WHEN EXISTS (SELECT 1 FROM legal_contention l, factual_contention f WHERE l.id = NEW.legal_id AND f.id = NEW.fact_id AND l.paper_id <> f.paper_id)
BEGIN SELECT RAISE(ABORT, 'a link joins contentions of two papers'); END;

CREATE TABLE contention_reference (                          -- a model reference, not from the rule text: the text of a contention names another contention of the paper by its number (Reference); the preparer types it
  paper_id TEXT NOT NULL REFERENCES paper (id),
  from_id  TEXT NOT NULL,                                    -- the id of the legal or factual contention whose text names the other: an id names one thing in a paper, so it says which kind
  to_id    TEXT NOT NULL,                                    -- the id of the contention that it names
  PRIMARY KEY (paper_id, from_id, to_id),
  CHECK (from_id <> to_id)                                   -- a contention does not name itself
);
-- Both ends are contentions of the paper that the row is for. The triggers run after the row is in, so that a row that a constraint above refuses (a missing id, a contention that names itself) is
-- refused by that constraint, and only for a paper that is there, so that a missing paper is the foreign key's to refuse.
CREATE TRIGGER contention_reference_same_paper AFTER INSERT ON contention_reference   -- the model: a reference names contentions that the paper has
WHEN EXISTS (SELECT 1 FROM paper p WHERE p.id = NEW.paper_id)
  AND ((NOT EXISTS (SELECT 1 FROM legal_contention c WHERE c.id = NEW.from_id AND c.paper_id = NEW.paper_id)
        AND NOT EXISTS (SELECT 1 FROM factual_contention c WHERE c.id = NEW.from_id AND c.paper_id = NEW.paper_id))
    OR (NOT EXISTS (SELECT 1 FROM legal_contention c WHERE c.id = NEW.to_id AND c.paper_id = NEW.paper_id)
        AND NOT EXISTS (SELECT 1 FROM factual_contention c WHERE c.id = NEW.to_id AND c.paper_id = NEW.paper_id)))
BEGIN SELECT RAISE(ABORT, 'a reference names a contention that its paper does not have'); END;

CREATE TRIGGER contention_reference_same_paper_update AFTER UPDATE OF paper_id, from_id, to_id ON contention_reference
WHEN EXISTS (SELECT 1 FROM paper p WHERE p.id = NEW.paper_id)
  AND ((NOT EXISTS (SELECT 1 FROM legal_contention c WHERE c.id = NEW.from_id AND c.paper_id = NEW.paper_id)
        AND NOT EXISTS (SELECT 1 FROM factual_contention c WHERE c.id = NEW.from_id AND c.paper_id = NEW.paper_id))
    OR (NOT EXISTS (SELECT 1 FROM legal_contention c WHERE c.id = NEW.to_id AND c.paper_id = NEW.paper_id)
        AND NOT EXISTS (SELECT 1 FROM factual_contention c WHERE c.id = NEW.to_id AND c.paper_id = NEW.paper_id)))
BEGIN SELECT RAISE(ABORT, 'a reference names a contention that its paper does not have'); END;

CREATE TABLE denial (                                        -- [b.4.denials] the denials of a paper that denies; rows are read in rowid order
  id       TEXT NOT NULL PRIMARY KEY CHECK (id GLOB '[A-Za-z0-9]*' AND id NOT GLOB '*[^A-Za-z0-9._-]*'),
  paper_id TEXT NOT NULL REFERENCES paper (id),
  denies   TEXT NOT NULL CHECK (length(trim(denies)) > 0),
  basis    TEXT NOT NULL CHECK (basis IN ('WARRANTED_ON_EVIDENCE', 'BELIEF_OR_LACK_OF_INFORMATION')),
  CHECK (id <> paper_id),                                    -- as for a legal contention
  CHECK (id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3', 'b_3_supported', 'b_3_identified', 'b_4', 'b_4_warranted', 'b_4_identified', 'b_4_none')
        AND NOT (id GLOB 'a_signer_[0-9]*' AND id NOT GLOB 'a_signer_*[^0-9]*'))   -- as for a legal contention
);
CREATE TABLE denial_evidence (                               -- [b.4.warranted] WARRANTED_ON_EVIDENCE: at least one row per denial (see views)
  denial_id   TEXT NOT NULL REFERENCES denial (id),
  evidence_id TEXT NOT NULL REFERENCES evidence (id),
  derivation  TEXT CHECK (derivation IS NULL OR length(trim(derivation)) > 0),
  PRIMARY KEY (denial_id, evidence_id)
);
CREATE TABLE denial_identification (                         -- [b.4.identified; b.4.belief] BELIEF_OR_LACK_OF_INFORMATION: exactly one row per denial (see views)
  denial_id  TEXT NOT NULL PRIMARY KEY REFERENCES denial (id),
  what       TEXT NOT NULL CHECK (length(trim(what)) > 0)
);

-- An id names one thing in a paper, whether it is a legal contention, a factual contention or a denial (Body): the document has a node for each, and a node has one
-- id. Each of the three tables has its own primary key; what a key cannot say, these triggers say, for the rows of one paper (another paper may use the id for another
-- kind of thing: the model's rule is the paper's). The ids that the document's own structure uses, and the id of the paper, are not the id of any of the three: the CHECK
-- constraints of the tables say so.
CREATE TRIGGER legal_contention_id_unique BEFORE INSERT ON legal_contention
WHEN EXISTS (SELECT 1 FROM factual_contention f WHERE f.id = NEW.id AND f.paper_id = NEW.paper_id)
  OR EXISTS (SELECT 1 FROM denial d WHERE d.id = NEW.id AND d.paper_id = NEW.paper_id)
BEGIN SELECT RAISE(ABORT, 'an id names one thing in a paper: it is used by a legal contention and by a factual contention or a denial'); END;

CREATE TRIGGER legal_contention_id_unique_update BEFORE UPDATE OF id, paper_id ON legal_contention
WHEN EXISTS (SELECT 1 FROM factual_contention f WHERE f.id = NEW.id AND f.paper_id = NEW.paper_id)
  OR EXISTS (SELECT 1 FROM denial d WHERE d.id = NEW.id AND d.paper_id = NEW.paper_id)
BEGIN SELECT RAISE(ABORT, 'an id names one thing in a paper: it is used by a legal contention and by a factual contention or a denial'); END;

CREATE TRIGGER factual_contention_id_unique BEFORE INSERT ON factual_contention
WHEN EXISTS (SELECT 1 FROM legal_contention l WHERE l.id = NEW.id AND l.paper_id = NEW.paper_id)
  OR EXISTS (SELECT 1 FROM denial d WHERE d.id = NEW.id AND d.paper_id = NEW.paper_id)
BEGIN SELECT RAISE(ABORT, 'an id names one thing in a paper: it is used by a factual contention and by a legal contention or a denial'); END;

CREATE TRIGGER factual_contention_id_unique_update BEFORE UPDATE OF id, paper_id ON factual_contention
WHEN EXISTS (SELECT 1 FROM legal_contention l WHERE l.id = NEW.id AND l.paper_id = NEW.paper_id)
  OR EXISTS (SELECT 1 FROM denial d WHERE d.id = NEW.id AND d.paper_id = NEW.paper_id)
BEGIN SELECT RAISE(ABORT, 'an id names one thing in a paper: it is used by a factual contention and by a legal contention or a denial'); END;

CREATE TRIGGER denial_id_unique BEFORE INSERT ON denial
WHEN EXISTS (SELECT 1 FROM legal_contention l WHERE l.id = NEW.id AND l.paper_id = NEW.paper_id)
  OR EXISTS (SELECT 1 FROM factual_contention f WHERE f.id = NEW.id AND f.paper_id = NEW.paper_id)
BEGIN SELECT RAISE(ABORT, 'an id names one thing in a paper: it is used by a denial and by a legal contention or a factual contention'); END;

CREATE TRIGGER denial_id_unique_update BEFORE UPDATE OF id, paper_id ON denial
WHEN EXISTS (SELECT 1 FROM legal_contention l WHERE l.id = NEW.id AND l.paper_id = NEW.paper_id)
  OR EXISTS (SELECT 1 FROM factual_contention f WHERE f.id = NEW.id AND f.paper_id = NEW.paper_id)
BEGIN SELECT RAISE(ABORT, 'an id names one thing in a paper: it is used by a denial and by a legal contention or a factual contention'); END;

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

CREATE VIEW v_evidenced_and_identified AS                    -- (b)(3): evidentiary support OR specific identification, not both: the two alternatives are exclusive
SELECT f.id AS object FROM factual_contention f
WHERE EXISTS (SELECT 1 FROM fact_evidence e WHERE e.fact_id = f.id)
  AND EXISTS (SELECT 1 FROM identification i WHERE i.fact_id = f.id);

CREATE VIEW v_warranted_denial_without_evidence AS           -- (b)(4): 'warranted on the evidence' needs at least one item of evidence
SELECT d.id AS object FROM denial d
WHERE d.basis = 'WARRANTED_ON_EVIDENCE' AND NOT EXISTS (SELECT 1 FROM denial_evidence e WHERE e.denial_id = d.id);

CREATE VIEW v_belief_denial_without_identification AS        -- (b)(4): 'if specifically so identified' needs the identification
SELECT d.id AS object FROM denial d
WHERE d.basis = 'BELIEF_OR_LACK_OF_INFORMATION' AND NOT EXISTS (SELECT 1 FROM denial_identification i WHERE i.denial_id = d.id);

CREATE VIEW v_denial_with_both_bases AS                      -- (b)(4): exactly one of the two bases, so the rows of the other are reported
SELECT d.id AS object FROM denial d
WHERE (d.basis = 'WARRANTED_ON_EVIDENCE' AND EXISTS (SELECT 1 FROM denial_identification i WHERE i.denial_id = d.id))
   OR (d.basis = 'BELIEF_OR_LACK_OF_INFORMATION' AND EXISTS (SELECT 1 FROM denial_evidence e WHERE e.denial_id = d.id));

CREATE VIEW v_denials_ambiguous AS                           -- (b)(4): a paper states that it denies none, or lists denials: not both
SELECT p.id AS object FROM paper p
WHERE p.denials_statement IS NOT NULL AND EXISTS (SELECT 1 FROM denial d WHERE d.paper_id = p.id);

CREATE VIEW v_signed_without_signature AS                    -- (a): a signed paper has a signature and at least one signer
SELECT p.id AS object FROM paper p
WHERE p.state = 'SIGNED'
  AND (NOT EXISTS (SELECT 1 FROM signature s WHERE s.paper_id = p.id) OR NOT EXISTS (SELECT 1 FROM signer g WHERE g.paper_id = p.id));

CREATE VIEW v_unsigned_with_signature AS                     -- (a): an unsigned paper has neither
SELECT p.id AS object FROM paper p
WHERE p.state = 'UNSIGNED'
  AND (EXISTS (SELECT 1 FROM signature s WHERE s.paper_id = p.id) OR EXISTS (SELECT 1 FROM signer g WHERE g.paper_id = p.id));

CREATE VIEW v_verified_without_affidavit AS                  -- (a): a verified paper has its affidavit
SELECT p.id AS object FROM paper p
WHERE p.verification = 'VERIFIED' AND NOT EXISTS (SELECT 1 FROM affidavit a WHERE a.paper_id = p.id);

CREATE VIEW v_affidavit_without_verification AS              -- (a): an affidavit belongs to a verified paper
SELECT p.id AS object FROM paper p
WHERE p.verification <> 'VERIFIED' AND EXISTS (SELECT 1 FROM affidavit a WHERE a.paper_id = p.id);

CREATE VIEW v_cross_paper_link AS                            -- the model: a link refers to contentions that the paper has
SELECT e.legal_id || ' -> ' || e.fact_id AS object FROM supports_edge e
JOIN legal_contention l ON l.id = e.legal_id
JOIN factual_contention f ON f.id = e.fact_id
WHERE l.paper_id <> f.paper_id;

CREATE VIEW v_dangling_reference AS                          -- the model: a reference names contentions that the paper has
SELECT r.from_id || ' -> ' || r.to_id AS object FROM contention_reference r
WHERE (NOT EXISTS (SELECT 1 FROM legal_contention c WHERE c.id = r.from_id AND c.paper_id = r.paper_id)
       AND NOT EXISTS (SELECT 1 FROM factual_contention c WHERE c.id = r.from_id AND c.paper_id = r.paper_id))
   OR (NOT EXISTS (SELECT 1 FROM legal_contention c WHERE c.id = r.to_id AND c.paper_id = r.paper_id)
       AND NOT EXISTS (SELECT 1 FROM factual_contention c WHERE c.id = r.to_id AND c.paper_id = r.paper_id));

CREATE VIEW v_id_in_two_kinds AS                             -- the model (Body): an id names one thing in a paper, whether a legal contention, a factual contention or a denial
SELECT l.id AS object FROM legal_contention l JOIN factual_contention f ON f.id = l.id AND f.paper_id = l.paper_id
UNION SELECT l.id FROM legal_contention l JOIN denial d ON d.id = l.id AND d.paper_id = l.paper_id
UNION SELECT f.id FROM factual_contention f JOIN denial d ON d.id = f.id AND d.paper_id = f.paper_id;

CREATE VIEW v_violation AS
SELECT '11(b)(2)' AS provision, 'legal contention without a warrant' AS problem, object FROM v_unwarranted_legal
UNION ALL SELECT '11(b)(2)', 'existing-law warrant without an authority', object FROM v_existing_law_without_authority
UNION ALL SELECT '11(b)(3)', 'factual contention with neither evidence nor a specific identification', object FROM v_unsupported_fact
UNION ALL SELECT '11(b)(3)', 'factual contention with evidence and a specific identification, which are exclusive alternatives', object FROM v_evidenced_and_identified
UNION ALL SELECT '11(b)(4)', 'denial warranted on the evidence without evidence', object FROM v_warranted_denial_without_evidence
UNION ALL SELECT '11(b)(4)', 'denial based on belief or a lack of information without an identification', object FROM v_belief_denial_without_identification
UNION ALL SELECT '11(b)(4)', 'denial with the support of the other basis as well', object FROM v_denial_with_both_bases
UNION ALL SELECT '11(b)(4)', 'paper states that it denies nothing and also lists denials', object FROM v_denials_ambiguous
UNION ALL SELECT '11(a)', 'signed paper without a signature or a signer', object FROM v_signed_without_signature
UNION ALL SELECT '11(a)', 'unsigned paper with a signature or a signer', object FROM v_unsigned_with_signature
UNION ALL SELECT '11(a)', 'verified paper without an affidavit', object FROM v_verified_without_affidavit
UNION ALL SELECT '11(a)', 'affidavit for a paper that is not verified', object FROM v_affidavit_without_verification
UNION ALL SELECT 'model', 'link joins contentions of two papers', object FROM v_cross_paper_link
UNION ALL SELECT 'model', 'reference names a contention that its paper does not have', object FROM v_dangling_reference
UNION ALL SELECT 'model', 'an id is used by two kinds of contention or denial of one paper', object FROM v_id_in_two_kinds;
