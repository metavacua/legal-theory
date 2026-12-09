package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.net.URI;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.denial.WarrantedOnEvidence;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.EvidenceId;
import io.github.metavacua.rule11.domain.factual.EvidenceItem;
import io.github.metavacua.rule11.domain.factual.EvidenceKind;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.factual.SourceRef;
import io.github.metavacua.rule11.domain.legal.ArgumentMode;
import io.github.metavacua.rule11.domain.legal.Authority;
import io.github.metavacua.rule11.domain.legal.AuthorityId;
import io.github.metavacua.rule11.domain.legal.AuthorityKind;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.legal.Warrant;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.ContentionRef;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.LinkBasis;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.Reference;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.SupportsLink;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.TestRegimes;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Frcp11AndCcp1287;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.signature.Affidavit;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.Signer;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.domain.signature.Verified;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.persistence.row.CorruptStoreException;
import io.github.metavacua.rule11.persistence.row.PaperToRows;
import io.github.metavacua.rule11.persistence.row.RegimeExcludedCategoryRow;
import io.github.metavacua.rule11.persistence.row.RegimeRows;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;

/**
 * The database and the model are two statements of what Rule 11 requires of a paper, and they must say the same. Each seeded defect is applied to both: to a
 * database that holds three stored papers, as the SQL that makes the defect, and to the model, as the construction through its constructors that makes the
 * same defect. A defect that the model cannot even say (an unsigned paper that has a signature: there is no such type) counts as forbidden by the model.
 *
 * <p>What the test requires of each defect: the database refuses the statement or reports the rows through a view exactly when the model forbids it; the
 * database gives the verdict that the case expects, by the constraint or the view that the case names, so that the two cannot agree on the wrong reason; the
 * model refuses with the exception that the case names, so that a mistake in the construction cannot pass for the model's refusal; and when the database
 * accepts the rows, the loader refuses them exactly when a view reports them. Rows that the database refuses are not there afterwards.
 *
 * <p>The rules on which the two knowingly differ are in {@link KnownDivergencesTest}.
 */
class DifferentialTest {

  /** What a case is about, so that the suite can show that it covers the cases the project needs. */
  private enum Theme {
    SIGNED, UNSIGNED, VERIFIED, NOT_VERIFIED, EXISTING_LAW, ARGUMENT, EVIDENCED, ANTICIPATED, WARRANTED_DENIAL, BELIEF_DENIAL, NO_DENIALS_STATED,
    ATTORNEY, UNREPRESENTED_PARTY, EMPTY_LIST, FOREIGN_KEY, SCOPE, DUPLICATE_NUMBER, DUPLICATE_ID, DANGLING_LINK, REFERENCE, VALUE, REGIME
  }

  private enum Database { REFUSES, REPORTS, ACCEPTS }

  /**
   * The model's side of a defect: a construction through the constructors of the model that must fail with a given exception (the exception is named, so that
   * a construction that fails for another reason, such as a mistake in the test, does not count), a construction that must succeed, or a statement that the
   * model has no way to say because the type of the thing does not have the component or the alternative.
   */
  private sealed interface Model permits Forbids, Allows, Unsayable { }

  private record Forbids(Class<? extends RuntimeException> by, Runnable construction) implements Model { }

  private record Allows(Runnable construction) implements Model { }

  private record Unsayable(String why) implements Model { }

  private record Defect(String what, Set<Theme> themes, String paper, Database database, String detail, Model model, String... sql) {
    @Override
    public String toString() {
      return what;
    }
  }

  private static Defect refused(String what, Set<Theme> themes, String refusedBy, Model model, String... sql) {
    return new Defect(what, themes, BaseStore.UNSIGNED, Database.REFUSES, refusedBy, model, sql);
  }

  private static Defect reported(String what, Set<Theme> themes, String paper, String view, Model model, String... sql) {
    return new Defect(what, themes, paper, Database.REPORTS, view, model, sql);
  }

  private static Defect accepted(String what, Set<Theme> themes, String paper, Model model, String... sql) {
    return new Defect(what, themes, paper, Database.ACCEPTS, "", model, sql);
  }

  private static Model forbids(Class<? extends RuntimeException> by, Runnable construction) {
    return new Forbids(by, construction);
  }

  private static Model allows(Runnable construction) {
    return new Allows(construction);
  }

  private static Model unsayable(String why) {
    return new Unsayable(why);
  }

  @TempDir
  static Path shared;
  private static BaseStore base;

  @BeforeAll
  static void makeBase() {
    base = new BaseStore(shared);
  }

  // ------------------------------------------------------------------------------------------------ the model's side

  private static final UnsignedPaper<Frcp11> U = PersistenceFixtures.unsigned("U1");
  private static final SignedPaper<Frcp11> S = PersistenceFixtures.signed("S1");
  private static final UnsignedPaper<Frcp11> N = PersistenceFixtures.smallest("N1");
  private static final ContactDetails CONTACT = new ContactDetails("an address", "someone@example.invalid", "+0 000");
  private static final String DIGEST = "'" + "c".repeat(64) + "'";

  private static LegalContention legal(int index) {
    return U.body().legal().get(index);
  }

  private static FactualContention fact(int index) {
    return U.body().facts().get(index);
  }

  private static Statement s(String text) {
    return Statement.of(text);
  }

  private static LegalContention numbered(LegalContention c, int number) {
    return new LegalContention(c.id(), number, c.kind(), c.heading(), c.text(), c.warrants());
  }

  private static LegalContention renamed(LegalContention c, String id, int number) {
    return new LegalContention(new ContentionId(id), number, c.kind(), c.heading(), c.text(), c.warrants());
  }

  private static FactualContention numbered(FactualContention f, int number) {
    return new FactualContention(f.id(), number, f.text(), f.support());
  }

  private static FactualContention renamed(FactualContention f, String id, int number) {
    return new FactualContention(new FactId(id), number, f.text(), f.support());
  }

  /** The body of the unsigned paper with other contentions or links. */
  private static Body bodyWith(List<LegalContention> legal, List<FactualContention> facts, List<SupportsLink> links) {
    Body b = U.body();
    return new Body(b.purpose(), legal, facts, b.denials(), links, b.verification());
  }

  /** The body of the unsigned paper with these references between its contentions (and no others), and its contentions as they are. */
  private static Body bodyWithReferences(Set<Reference> references) {
    Body b = U.body();
    return new Body(b.purpose(), b.legal(), b.facts(), b.denials(), b.links(), b.verification(), b.inquiry(), references);
  }

  private static ContentionRef.Legal legalRef(int index) {
    return new ContentionRef.Legal(legal(index).id());
  }

  private static ContentionRef.Factual factRef(int index) {
    return new ContentionRef.Factual(fact(index).id());
  }

  /** The id under which the store names the regime that Rule 11 and section 128.7 both bind. */
  private static final String BOTH = "FRCP 11 + CCP 128.7";

  /** The statements that put a regime in the database as the adapter would: the regime, and the categories that it excludes. */
  private static List<String> regimeSql(String id, Regime regime) {
    RegimeRows rows = new PaperToRows(RegimeCatalogue.standard()).regime(id, regime);
    List<String> sql = new ArrayList<>();
    sql.add("INSERT INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) VALUES ('" + rows.regime().id() + "', '" + rows.regime().improperPurposeScope() + "', "
        + (rows.regime().safeHarborDays().isPresent() ? String.valueOf(rows.regime().safeHarborDays().getAsInt()) : "NULL") + ", '" + rows.regime().sourceStatus() + "')");
    for (RegimeExcludedCategoryRow excluded : rows.excluded())
      sql.add("INSERT INTO regime_excluded_category (regime_id, category) VALUES ('" + excluded.regimeId() + "', '" + excluded.category() + "')");
    return sql;
  }

  /** The statements of a list, and then these. */
  private static String[] then(List<String> first, String... more) {
    List<String> all = new ArrayList<>(first);
    all.addAll(List.of(more));
    return all.toArray(String[]::new);
  }

  private static Header headerOf(UnsignedPaper<Frcp11> paper, PaperCategory category) {
    Header h = paper.header();
    return new Header(h.id(), category, h.title(), h.court(), h.matter(), h.proponent(), h.date());
  }

  private static List<SupportsLink> linksPlus(SupportsLink link) {
    List<SupportsLink> links = new ArrayList<>(U.body().links());
    links.add(link);
    return links;
  }

  private static Denial firstDenial() {
    return ((Denials.Some) U.body().denials()).denials().getFirst();
  }

  /** The body of the unsigned paper with one more denial. */
  private static Body withDenial(Denial extra) {
    List<Denial> denials = new ArrayList<>(((Denials.Some) U.body().denials()).denials());
    denials.add(extra);
    Body b = U.body();
    return new Body(b.purpose(), b.legal(), b.facts(), new Denials.Some(denials), b.links(), b.verification());
  }

  // ------------------------------------------------------------------------------------------------ the defects

  private static final List<Defect> DEFECTS = List.of(
      // ---- Rule 11(a): the signature, in both states of a paper
      reported("a signed paper loses its signature", EnumSet.of(Theme.SIGNED), BaseStore.SIGNED, "v_signed_without_signature",
          forbids(NullPointerException.class, () -> new SignedPaper<>(S.content(), null)),
          "DELETE FROM signature WHERE paper_id = 'S1'"),
      reported("a signed paper loses all its signers", EnumSet.of(Theme.SIGNED, Theme.EMPTY_LIST), BaseStore.SIGNED, "v_signed_without_signature",
          forbids(IllegalArgumentException.class, () -> new Signature(List.of(), S.signature().date(), S.signature().contentDigest())),
          "DELETE FROM signer WHERE paper_id = 'S1'"),
      reported("an unsigned paper has a signature", EnumSet.of(Theme.UNSIGNED), BaseStore.SMALLEST, "v_unsigned_with_signature",
          unsayable("an UnsignedPaper has no signature: signing makes a SignedPaper"),
          "INSERT INTO signature (paper_id, signed_on, content_sha256) VALUES ('N1', '2000-01-03', " + DIGEST + ")"),
      reported("a signed paper is marked unsigned and keeps its signers", EnumSet.of(Theme.UNSIGNED, Theme.SIGNED), BaseStore.SIGNED, "v_unsigned_with_signature",
          unsayable("the state of a paper is its type: an UnsignedPaper has no signers"),
          "UPDATE paper SET state = 'UNSIGNED' WHERE id = 'S1'"),
      reported("a paper is marked signed and has no signature", EnumSet.of(Theme.SIGNED), BaseStore.SMALLEST, "v_signed_without_signature",
          forbids(NullPointerException.class, () -> new SignedPaper<>(N.content(), null)),
          "UPDATE paper SET state = 'SIGNED' WHERE id = 'N1'"),
      refused("a state that is neither unsigned nor signed", EnumSet.of(Theme.UNSIGNED, Theme.SIGNED), "CHECK constraint failed: state IN",
          unsayable("Paper is sealed: UnsignedPaper or SignedPaper"),
          "UPDATE paper SET state = 'PENDING' WHERE id = 'N1'"),
      accepted("a signed paper gets a further signer", EnumSet.of(Theme.SIGNED), BaseStore.SIGNED,
          allows(() -> {
            List<Signer> three = new ArrayList<>(S.signature().signers());
            three.add(new UnrepresentedParty("C. Fixture (a placeholder)", CONTACT));
            new Signature(three, S.signature().date(), S.signature().contentDigest());
          }),
          "INSERT INTO signer (paper_id, kind, name, address, email, telephone) VALUES ('S1', 'UNREPRESENTED_PARTY', 'C. Fixture', 'an address', 'c@example.invalid', '1')"),
      refused("an attorney of record with no name", EnumSet.of(Theme.ATTORNEY), "CHECK constraint failed: length(trim(name)) > 0",
          forbids(IllegalArgumentException.class, () -> new AttorneyOfRecord(" ", CONTACT)),
          "INSERT INTO signer (paper_id, kind, name, address, email, telephone) VALUES ('S1', 'ATTORNEY_OF_RECORD', ' ', 'an address', 'a@example.invalid', '1')"),
      refused("an unrepresented party with no e-mail address", EnumSet.of(Theme.UNREPRESENTED_PARTY), "CHECK constraint failed: length(trim(email)) > 0",
          forbids(IllegalArgumentException.class, () -> new UnrepresentedParty("a name", new ContactDetails("an address", " ", "+0 000"))),
          "INSERT INTO signer (paper_id, kind, name, address, email, telephone) VALUES ('S1', 'UNREPRESENTED_PARTY', 'a name', 'an address', ' ', '1')"),
      refused("a signer who is neither an attorney of record nor an unrepresented party", EnumSet.of(Theme.ATTORNEY, Theme.UNREPRESENTED_PARTY),
          "CHECK constraint failed: kind IN", unsayable("Signer is sealed: AttorneyOfRecord or UnrepresentedParty"),
          "INSERT INTO signer (paper_id, kind, name, address, email, telephone) VALUES ('S1', 'JUDGE', 'a name', 'an address', 'a@example.invalid', '1')"),

      // ---- Rule 11(a): verification, in both alternatives
      reported("a verified paper loses its affidavit", EnumSet.of(Theme.VERIFIED), BaseStore.UNSIGNED, "v_verified_without_affidavit",
          forbids(NullPointerException.class, () -> new Verified(null)),
          "DELETE FROM affidavit WHERE paper_id = 'U1'"),
      reported("a paper that is not verified has an affidavit", EnumSet.of(Theme.NOT_VERIFIED), BaseStore.SMALLEST, "v_affidavit_without_verification",
          unsayable("NotRequired has no affidavit: a paper with an affidavit is Verified"),
          "INSERT INTO affidavit (paper_id, declarant, text) VALUES ('N1', 'a declarant', 'a declaration')"),
      refused("an affidavit with no declarant", EnumSet.of(Theme.VERIFIED), "CHECK constraint failed: length(trim(declarant)) > 0",
          forbids(IllegalArgumentException.class, () -> new Affidavit("  ", s("a declaration"))),
          "UPDATE affidavit SET declarant = '  ' WHERE paper_id = 'U1'"),

      // ---- Rule 11(b)(2): legal contentions and their warrants, in both alternatives
      reported("a legal contention loses its only warrant", EnumSet.of(Theme.EMPTY_LIST, Theme.ARGUMENT), BaseStore.UNSIGNED, "v_unwarranted_legal",
          forbids(IllegalArgumentException.class, () -> new LegalContention(legal(1).id(), legal(1).number(), legal(1).kind(), legal(1).heading(), legal(1).text(), List.of())),
          "DELETE FROM warrant WHERE legal_contention_id = 'U1-L2'"),
      reported("a warrant of existing law loses its authorities", EnumSet.of(Theme.EMPTY_LIST, Theme.EXISTING_LAW), BaseStore.UNSIGNED, "v_existing_law_without_authority",
          forbids(IllegalArgumentException.class, () -> new ExistingLaw(List.of())),
          "DELETE FROM warrant_authority WHERE warrant_id = (SELECT id FROM warrant WHERE legal_contention_id = 'U1-L1' AND kind = 'EXISTING_LAW')"),
      refused("a warrant that is an argument and states none", EnumSet.of(Theme.ARGUMENT), "CHECK constraint failed: (kind = 'EXISTING_LAW'",
          forbids(NullPointerException.class, () -> new NonfrivolousArgument(ArgumentMode.EXTEND, null, List.of())),
          "INSERT INTO warrant (legal_contention_id, kind, mode) VALUES ('U1-L2', 'ARGUMENT', 'EXTEND')"),
      refused("a warrant of existing law that also states an argument", EnumSet.of(Theme.EXISTING_LAW), "CHECK constraint failed: (kind = 'EXISTING_LAW'",
          unsayable("ExistingLaw has authorities and no argument"),
          "INSERT INTO warrant (legal_contention_id, kind, argument) VALUES ('U1-L2', 'EXISTING_LAW', 'an argument')"),
      refused("an argument whose mode is none of the four", EnumSet.of(Theme.ARGUMENT), "CHECK constraint failed: mode IN",
          unsayable("ArgumentMode has four constants"),
          "INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES ('U1-L2', 'ARGUMENT', 'ABOLISH', 'an argument')"),
      refused("a legal contention numbered 0", EnumSet.of(Theme.VALUE), "CHECK constraint failed: typeof(seq) = 'integer' AND seq >= 1",
          forbids(IllegalArgumentException.class, () -> numbered(legal(0), 0)),
          "UPDATE legal_contention SET seq = 0 WHERE id = 'U1-L1'"),
      refused("two legal contentions with one number", EnumSet.of(Theme.DUPLICATE_NUMBER), "UNIQUE constraint failed: legal_contention.paper_id, legal_contention.seq",
          forbids(IllegalArgumentException.class, () -> bodyWith(List.of(legal(0), numbered(legal(1), 1)), U.body().facts(), List.of())),
          "UPDATE legal_contention SET seq = 1 WHERE id = 'U1-L2'"),
      refused("two legal contentions with one id", EnumSet.of(Theme.DUPLICATE_ID), "UNIQUE constraint failed: legal_contention.id",
          forbids(IllegalArgumentException.class, () -> bodyWith(List.of(legal(0), legal(1), renamed(legal(1), legal(0).id().value(), 3)), U.body().facts(), List.of())),
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('U1-L1', 'U1', 3, 'CLAIM', NULL, 'A third.')"),
      refused("a legal contention with no text", EnumSet.of(Theme.VALUE), "CHECK constraint failed: length(trim(text)) > 0",
          forbids(IllegalArgumentException.class, () -> s("   ")),
          "UPDATE legal_contention SET text = '   ' WHERE id = 'U1-L1'"),
      refused("a legal contention with a heading that says nothing", EnumSet.of(Theme.VALUE), "CHECK constraint failed: heading IS NULL OR length(trim(heading)) > 0",
          forbids(IllegalArgumentException.class, () -> new LegalContention(legal(0).id(), legal(0).number(), legal(0).kind(), Optional.of(s("   ")), legal(0).text(), legal(0).warrants())),
          "UPDATE legal_contention SET heading = '   ' WHERE id = 'U1-L1'"),
      accepted("a legal contention that has no heading", EnumSet.of(Theme.VALUE), BaseStore.UNSIGNED,
          allows(() -> new LegalContention(legal(0).id(), legal(0).number(), legal(0).kind(), Optional.empty(), legal(0).text(), legal(0).warrants())),
          "UPDATE legal_contention SET heading = NULL WHERE id = 'U1-L1'"),

      // ---- Rule 11(b)(3): factual contentions, in both alternatives
      reported("a factual contention with neither evidence nor identification", EnumSet.of(Theme.EMPTY_LIST, Theme.EVIDENCED, Theme.ANTICIPATED), BaseStore.UNSIGNED, "v_unsupported_fact",
          forbids(IllegalArgumentException.class, () -> new Evidenced(List.of())),
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-F4', 'U1', 4, 'A bare assertion.')"),
      reported("an identified contention loses its identification", EnumSet.of(Theme.EMPTY_LIST, Theme.EVIDENCED, Theme.ANTICIPATED), BaseStore.UNSIGNED, "v_unsupported_fact",
          forbids(IllegalArgumentException.class, () -> new Evidenced(List.of())),
          "DELETE FROM identification WHERE fact_id = 'U1-F3'"),
      refused("a contention that has evidentiary support is specifically so identified as well", EnumSet.of(Theme.EVIDENCED, Theme.ANTICIPATED),
          "a factual contention that has evidentiary support is not also specifically so identified",
          unsayable("a FactSupport is Evidenced or Anticipated, the rule's two alternatives: a contention is not both"),
          "INSERT INTO identification (fact_id) VALUES ('U1-F1')"),
      refused("a contention that is specifically so identified has evidentiary support as well", EnumSet.of(Theme.EVIDENCED, Theme.ANTICIPATED),
          "a factual contention that is specifically so identified does not also have evidentiary support",
          unsayable("a FactSupport is Evidenced or Anticipated, the rule's two alternatives: a contention is not both"),
          "INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F3', 'EV-PF1', NULL)"),
      refused("an identification moves to a contention that has evidentiary support", EnumSet.of(Theme.EVIDENCED, Theme.ANTICIPATED),
          "a factual contention that has evidentiary support is not also specifically so identified",
          unsayable("a FactSupport is Evidenced or Anticipated, the rule's two alternatives: a contention is not both"),
          "UPDATE identification SET fact_id = 'U1-F1' WHERE fact_id = 'U1-F3'"),
      refused("evidence moves to a contention that is specifically so identified", EnumSet.of(Theme.EVIDENCED, Theme.ANTICIPATED),
          "a factual contention that is specifically so identified does not also have evidentiary support",
          unsayable("a FactSupport is Evidenced or Anticipated, the rule's two alternatives: a contention is not both"),
          "UPDATE fact_evidence SET fact_id = 'U1-F3' WHERE fact_id = 'U1-F1' AND evidence_id = 'EV-PF1'"),
      refused("a contention that is specifically so identified twice", EnumSet.of(Theme.ANTICIPATED, Theme.DUPLICATE_ID), "UNIQUE constraint failed: identification.fact_id",
          unsayable("an Anticipated contention is the identification itself: it has no list of identifications"),
          "INSERT INTO identification (fact_id, what) VALUES ('U1-F3', 'a second thing')"),
      accepted("an evidenced contention exchanges its evidence for an identification", EnumSet.of(Theme.EVIDENCED, Theme.ANTICIPATED), BaseStore.UNSIGNED,
          allows(() -> new FactualContention(fact(0).id(), fact(0).number(), fact(0).text(), new Anticipated(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()))),
          "DELETE FROM fact_evidence WHERE fact_id = 'U1-F1'", "INSERT INTO identification (fact_id) VALUES ('U1-F1')"),
      refused("an identification that says nothing of what it identifies", EnumSet.of(Theme.ANTICIPATED, Theme.VALUE), "CHECK constraint failed: what IS NULL OR",
          forbids(IllegalArgumentException.class, () -> new Anticipated(Optional.of(s(" ")), Optional.empty(), Optional.empty(), Optional.empty())),
          "UPDATE identification SET what = ' ' WHERE fact_id = 'U1-F3'"),
      refused("an identification that says why support is likely and says nothing", EnumSet.of(Theme.ANTICIPATED, Theme.VALUE), "CHECK constraint failed: why_likely IS NULL OR",
          forbids(IllegalArgumentException.class, () -> new Anticipated(Optional.empty(), Optional.of(s(" ")), Optional.empty(), Optional.empty())),
          "UPDATE identification SET why_likely = ' ' WHERE fact_id = 'U1-F3'"),
      refused("an identification that states a plan and says nothing", EnumSet.of(Theme.ANTICIPATED, Theme.VALUE), "CHECK constraint failed: plan IS NULL OR",
          forbids(IllegalArgumentException.class, () -> new Anticipated(Optional.empty(), Optional.empty(), Optional.of(s(" ")), Optional.empty())),
          "UPDATE identification SET plan = ' ' WHERE fact_id = 'U1-F3'"),
      refused("an identification whose source has a label that says nothing", EnumSet.of(Theme.ANTICIPATED, Theme.VALUE), "CHECK constraint failed: source_ref IS NULL OR",
          forbids(IllegalArgumentException.class, () -> new SourceRef(" ", Optional.empty())),
          "UPDATE identification SET source_ref = ' ' WHERE fact_id = 'U1-F2'"),
      refused("an identification whose source has a link that says nothing", EnumSet.of(Theme.ANTICIPATED, Theme.VALUE), "CHECK constraint failed: source_href IS NULL OR",
          forbids(IllegalArgumentException.class, () -> new SourceRef("a label", Optional.of(URI.create(" ")))),
          "UPDATE identification SET source_href = ' ' WHERE fact_id = 'U1-F2'"),
      refused("an identification whose source has a link and no label", EnumSet.of(Theme.ANTICIPATED, Theme.VALUE), "CHECK constraint failed: source_href IS NULL OR source_ref IS NOT NULL",
          unsayable("a SourceRef has a label, and its link is the optional part"),
          "UPDATE identification SET source_href = 'evidence/x.md' WHERE fact_id = 'U1-F3'"),
      accepted("an identification that states only what it identifies", EnumSet.of(Theme.ANTICIPATED), BaseStore.UNSIGNED,
          allows(() -> new Anticipated(Optional.of(s("a thing")), Optional.empty(), Optional.empty(), Optional.empty())),
          "UPDATE identification SET why_likely = NULL, plan = NULL WHERE fact_id = 'U1-F2'"),
      accepted("an identification that states nothing beyond the contention's own sentence", EnumSet.of(Theme.ANTICIPATED), BaseStore.UNSIGNED,
          allows(() -> new Anticipated(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())),
          "UPDATE identification SET what = NULL, why_likely = NULL, plan = NULL, source_ref = NULL, source_href = NULL WHERE fact_id = 'U1-F2'"),
      refused("evidence whose locator says nothing", EnumSet.of(Theme.EVIDENCED, Theme.VALUE), "CHECK constraint failed: locator IS NULL OR length(trim(locator)) > 0",
          forbids(IllegalArgumentException.class, () -> new EvidenceItem(new EvidenceId("EV-X"), EvidenceKind.WEB_PAGE, s("an item"), URI.create("a-source"), Optional.of(" "), Optional.empty(), Optional.empty(), false)),
          "UPDATE evidence SET locator = ' ' WHERE id = 'EV-PF2'"),
      accepted("evidence that has no locator", EnumSet.of(Theme.EVIDENCED), BaseStore.UNSIGNED,
          allows(() -> new EvidenceItem(new EvidenceId("EV-X"), EvidenceKind.WEB_PAGE, s("an item"), URI.create("a-source"), Optional.empty(), Optional.empty(), Optional.empty(), false)),
          "UPDATE evidence SET locator = NULL WHERE id = 'EV-PF2'"),
      refused("an authority whose url says nothing", EnumSet.of(Theme.EXISTING_LAW, Theme.VALUE), "CHECK constraint failed: url IS NULL OR length(trim(url)) > 0",
          forbids(IllegalArgumentException.class, () -> new Authority(new AuthorityId("AU-X"), AuthorityKind.RULE, "a rule", Optional.of(URI.create("")))),
          "UPDATE authority SET url = '  ' WHERE id = 'AU-PF1'"),
      accepted("an authority that has no url", EnumSet.of(Theme.EXISTING_LAW), BaseStore.UNSIGNED,
          allows(() -> new Authority(new AuthorityId("AU-X"), AuthorityKind.RULE, "a rule", Optional.empty())),
          "UPDATE authority SET url = NULL WHERE id = 'AU-PF1'"),
      refused("a derivation of evidence that says nothing", EnumSet.of(Theme.EVIDENCED, Theme.VALUE), "CHECK constraint failed: derivation IS NULL OR length(trim(derivation)) > 0",
          forbids(IllegalArgumentException.class, () -> new EvidenceLink(PersistenceFixtures.PAGE, Optional.of(s(" ")))),
          "UPDATE fact_evidence SET derivation = ' ' WHERE fact_id = 'U1-F1' AND evidence_id = 'EV-PF2'"),
      refused("a factual contention numbered 0", EnumSet.of(Theme.VALUE), "CHECK constraint failed: typeof(seq) = 'integer' AND seq >= 1",
          forbids(IllegalArgumentException.class, () -> numbered(fact(0), 0)),
          "UPDATE factual_contention SET seq = 0 WHERE id = 'U1-F1'"),
      refused("two factual contentions with one number", EnumSet.of(Theme.DUPLICATE_NUMBER), "UNIQUE constraint failed: factual_contention.paper_id, factual_contention.seq",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), List.of(fact(0), numbered(fact(1), 1), fact(2)), List.of())),
          "UPDATE factual_contention SET seq = 1 WHERE id = 'U1-F2'"),
      refused("two factual contentions with one id", EnumSet.of(Theme.DUPLICATE_ID), "UNIQUE constraint failed: factual_contention.id",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), List.of(fact(0), fact(1), fact(2), renamed(fact(2), fact(0).id().value(), 4)), List.of())),
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-F1', 'U1', 4, 'A fourth.')"),
      refused("evidence whose digest has the wrong length", EnumSet.of(Theme.EVIDENCED, Theme.VALUE), "CHECK constraint failed: sha256 IS NULL OR",
          forbids(IllegalArgumentException.class, () -> new Sha256("abc")),
          "UPDATE evidence SET sha256 = 'abc' WHERE id = 'EV-PF1'"),
      refused("evidence whose digest is in upper case", EnumSet.of(Theme.EVIDENCED, Theme.VALUE), "CHECK constraint failed: sha256 IS NULL OR",
          forbids(IllegalArgumentException.class, () -> new Sha256("A".repeat(64))),
          "UPDATE evidence SET sha256 = '" + "A".repeat(64) + "' WHERE id = 'EV-PF1'"),
      refused("evidence read on a day that does not exist", EnumSet.of(Theme.EVIDENCED, Theme.VALUE), "CHECK constraint failed: retrieved IS NULL OR date(retrieved) IS retrieved",
          forbids(DateTimeException.class, () -> LocalDate.of(2000, 2, 30)),
          "UPDATE evidence SET retrieved = '2000-02-30' WHERE id = 'EV-PF1'"),
      refused("evidence that a contention cites and the store does not have", EnumSet.of(Theme.EVIDENCED, Theme.FOREIGN_KEY), "FOREIGN KEY constraint failed",
          unsayable("an EvidenceLink holds the item itself, so it cannot refer to one that does not exist"),
          "INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F1', 'EV-NOPE', NULL)"),

      refused("a topic that says nothing", EnumSet.of(Theme.VALUE), "CHECK constraint failed: length(trim(topic)) > 0",
          forbids(IllegalArgumentException.class, () -> new FactualContention(fact(0).id(), fact(0).number(), fact(0).text(), fact(0).support(), Set.of("   "))),
          "INSERT INTO fact_topic (fact_id, topic) VALUES ('U1-F3', '   ')"),
      refused("a topic of a contention that does not exist", EnumSet.of(Theme.FOREIGN_KEY), "FOREIGN KEY constraint failed",
          unsayable("a topic is a component of the factual contention that carries it: there is no topic without one"),
          "INSERT INTO fact_topic (fact_id, topic) VALUES ('U1-F9', 'restraint')"),
      refused("the same topic twice for one contention", EnumSet.of(Theme.DUPLICATE_ID), "UNIQUE constraint failed: fact_topic.fact_id, fact_topic.topic",
          unsayable("the topics of a contention are a Set: a topic is in it once"),
          "INSERT INTO fact_topic (fact_id, topic) VALUES ('U1-F1', 'restraint')"),
      accepted("a contention gains a topic", EnumSet.of(Theme.VALUE), BaseStore.UNSIGNED,
          allows(() -> new FactualContention(fact(2).id(), fact(2).number(), fact(2).text(), fact(2).support(), Set.of("a subject"))),
          "INSERT INTO fact_topic (fact_id, topic) VALUES ('U1-F3', 'a subject')"),

      // ---- an id names one thing in a paper: a legal contention, a factual contention and a denial have no id in common (the document has a node for each)
      refused("a legal contention with the id of a factual contention of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> bodyWith(List.of(legal(0), legal(1), renamed(legal(1), fact(0).id().value(), 3)), U.body().facts(), List.of())),
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('U1-F1', 'U1', 3, 'CLAIM', NULL, 'A third.')"),
      refused("a legal contention with the id of a denial of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> bodyWith(List.of(legal(0), legal(1), renamed(legal(1), firstDenial().id().value(), 3)), U.body().facts(), List.of())),
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('U1-D1', 'U1', 3, 'CLAIM', NULL, 'A third.')"),
      refused("a factual contention with the id of a legal contention of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), List.of(fact(0), fact(1), fact(2), renamed(fact(2), legal(0).id().value(), 4)), List.of())),
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-L1', 'U1', 4, 'A fourth.')"),
      refused("a factual contention with the id of a denial of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), List.of(fact(0), fact(1), fact(2), renamed(fact(2), firstDenial().id().value(), 4)), List.of())),
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1-D1', 'U1', 4, 'A fourth.')"),
      refused("a denial with the id of a legal contention of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> withDenial(new Denial(new DenialId(legal(0).id().value()), s("A third denial."), firstDenial().basis()))),
          "INSERT INTO denial (id, paper_id, denies, basis) VALUES ('U1-L1', 'U1', 'A third denial.', 'BELIEF_OR_LACK_OF_INFORMATION')"),
      refused("a denial with the id of a factual contention of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> withDenial(new Denial(new DenialId(fact(0).id().value()), s("A third denial."), firstDenial().basis()))),
          "INSERT INTO denial (id, paper_id, denies, basis) VALUES ('U1-F1', 'U1', 'A third denial.', 'BELIEF_OR_LACK_OF_INFORMATION')"),
      refused("a legal contention is given the id of a factual contention of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> bodyWith(List.of(legal(0), renamed(legal(1), fact(0).id().value(), 2)), U.body().facts(), List.of())),
          "UPDATE legal_contention SET id = 'U1-F1' WHERE id = 'U1-L2'"),
      refused("a factual contention is given the id of a denial of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), List.of(fact(0), fact(1), renamed(fact(2), firstDenial().id().value(), 3)), List.of())),
          "UPDATE factual_contention SET id = 'U1-D1' WHERE id = 'U1-F3'"),
      refused("a denial is given the id of a legal contention of its paper", EnumSet.of(Theme.DUPLICATE_ID), "an id names one thing in a paper",
          forbids(IllegalArgumentException.class, () -> withDenial(new Denial(new DenialId(legal(0).id().value()), s("A third denial."), firstDenial().basis()))),
          "UPDATE denial SET id = 'U1-L1' WHERE id = 'U1-D2'"),
      // ---- and none of them has an id that the structure of the document gives a node of its own, or the id of the paper (the document has a node for each, and a node has one id)
      refused("a legal contention called as the identity of the document is called", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3'",
          forbids(IllegalArgumentException.class, () -> bodyWith(List.of(legal(0), legal(1), renamed(legal(1), "identity", 3)), U.body().facts(), List.of())),
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('identity', 'U1', 3, 'CLAIM', NULL, 'A third.')"),
      refused("a legal contention called as the paragraph of a signer is called", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3'",
          forbids(IllegalArgumentException.class, () -> bodyWith(List.of(legal(0), legal(1), renamed(legal(1), "a_signer_12", 3)), U.body().facts(), List.of())),
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('a_signer_12', 'U1', 3, 'CLAIM', NULL, 'A third.')"),
      refused("a factual contention called as the second section of (b) is called", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3'",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), List.of(fact(0), fact(1), fact(2), renamed(fact(2), "b_2", 4)), List.of())),
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('b_2', 'U1', 4, 'A fourth.')"),
      refused("a denial called as the paragraph of the statement that there are no denials is called", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3'",
          forbids(IllegalArgumentException.class, () -> withDenial(new Denial(new DenialId("b_4_none"), s("A third denial."), firstDenial().basis()))),
          "INSERT INTO denial (id, paper_id, denies, basis) VALUES ('b_4_none', 'U1', 'A third denial.', 'BELIEF_OR_LACK_OF_INFORMATION')"),
      refused("a legal contention with the id of its paper", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id <> paper_id",
          forbids(IllegalArgumentException.class, () -> UnsignedPaper.draft(new Frcp11(), U.header(), bodyWith(List.of(legal(0), legal(1), renamed(legal(1), "U1", 3)), U.body().facts(), List.of()))),
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('U1', 'U1', 3, 'CLAIM', NULL, 'A third.')"),
      refused("a factual contention with the id of its paper", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id <> paper_id",
          forbids(IllegalArgumentException.class, () -> UnsignedPaper.draft(new Frcp11(), U.header(), bodyWith(U.body().legal(), List.of(fact(0), fact(1), fact(2), renamed(fact(2), "U1", 4)), List.of()))),
          "INSERT INTO factual_contention (id, paper_id, seq, text) VALUES ('U1', 'U1', 4, 'A fourth.')"),
      refused("a denial with the id of its paper", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id <> paper_id",
          forbids(IllegalArgumentException.class, () -> UnsignedPaper.draft(new Frcp11(), U.header(), withDenial(new Denial(new DenialId("U1"), s("A third denial."), firstDenial().basis())))),
          "INSERT INTO denial (id, paper_id, denies, basis) VALUES ('U1', 'U1', 'A third denial.', 'BELIEF_OR_LACK_OF_INFORMATION')"),
      refused("a paper called as the identity of a document is called", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3'",
          forbids(IllegalArgumentException.class, () -> new PaperId("identity")),
          "INSERT INTO paper (id, regime_id, category, title, matter, proponent, doc_date, purpose_text, verification, state) VALUES ('identity', 'FRCP 11', 'OTHER_PAPER', 'a title', 'a matter', 'a proponent', '2000-01-01', 'a purpose', 'NOT_REQUIRED', 'UNSIGNED')"),
      refused("a paper called as the paragraph of a signer is called", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), "CHECK constraint failed: id NOT IN ('identity', 'identity_1', 'a', 'a_unsigned', 'a_signed', 'a_verification', 'b', 'b_lead', 'b_lead_1', 'b_lead_2', 'b_1', 'b_1_1', 'b_2', 'b_3'",
          forbids(IllegalArgumentException.class, () -> new PaperId("a_signer_3")),
          "INSERT INTO paper (id, regime_id, category, title, matter, proponent, doc_date, purpose_text, verification, state) VALUES ('a_signer_3', 'FRCP 11', 'OTHER_PAPER', 'a title', 'a matter', 'a proponent', '2000-01-01', 'a purpose', 'NOT_REQUIRED', 'UNSIGNED')"),
      accepted("a paper, a contention and a denial called by ids that only look like the structure's", EnumSet.of(Theme.DUPLICATE_ID, Theme.VALUE), BaseStore.SMALLEST,
          allows(() -> new PaperId("a_signer_x")),
          "INSERT INTO paper (id, regime_id, category, title, matter, proponent, doc_date, purpose_text, verification, state) VALUES ('a_signer_x', 'FRCP 11', 'OTHER_PAPER', 'a title', 'a matter', 'a proponent', '2000-01-01', 'a purpose', 'NOT_REQUIRED', 'UNSIGNED')", "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('Identity', 'N1', 1, 'CLAIM', NULL, 'A claim.')",
          "INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES ('Identity', 'ARGUMENT', 'EXTEND', 'an argument')"),
      accepted("a contention of another paper has the id that a factual contention of this paper has", EnumSet.of(Theme.DUPLICATE_ID), BaseStore.SMALLEST,
          allows(() -> new Body(N.body().purpose(), List.of(new LegalContention(new ContentionId(fact(0).id().value()), 1, ContentionKind.CLAIM, Optional.empty(),
              s("A claim of another paper."), List.of(new NonfrivolousArgument(ArgumentMode.EXTEND, s("an argument"), List.of())))), List.of(), N.body().denials(), List.of(), N.body().verification())),
          "INSERT INTO legal_contention (id, paper_id, seq, kind, heading, text) VALUES ('U1-F1', 'N1', 1, 'CLAIM', NULL, 'A claim of another paper.')",
          "INSERT INTO warrant (legal_contention_id, kind, mode, argument) VALUES ('U1-F1', 'ARGUMENT', 'EXTEND', 'an argument')"),

      // ---- the links between a legal and a factual contention
      refused("a link to a factual contention that does not exist", EnumSet.of(Theme.DANGLING_LINK, Theme.FOREIGN_KEY), "FOREIGN KEY constraint failed",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), U.body().facts(), linksPlus(new SupportsLink(legal(1).id(), new FactId("U1-F9"), LinkBasis.PROPOSED)))),
          "INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES ('U1-L2', 'U1-F9', 'PROPOSED')"),
      refused("a link from a legal contention that does not exist", EnumSet.of(Theme.DANGLING_LINK, Theme.FOREIGN_KEY), "FOREIGN KEY constraint failed",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), U.body().facts(), linksPlus(new SupportsLink(new ContentionId("U1-L9"), fact(0).id(), LinkBasis.PROPOSED)))),
          "INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES ('U1-L9', 'U1-F1', 'PROPOSED')"),
      refused("a link between contentions of two papers", EnumSet.of(Theme.DANGLING_LINK), "a link joins contentions of two papers",
          forbids(IllegalArgumentException.class, () -> bodyWith(U.body().legal(), U.body().facts(), linksPlus(new SupportsLink(legal(1).id(), S.body().facts().get(0).id(), LinkBasis.PROPOSED)))),
          "INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES ('U1-L2', 'S1-F1', 'PROPOSED')"),
      reported("a contention moves to another paper and its links now cross", EnumSet.of(Theme.DANGLING_LINK), BaseStore.UNSIGNED, "v_cross_paper_link",
          forbids(IllegalArgumentException.class, () -> bodyWith(List.of(legal(0)), U.body().facts(), U.body().links())),
          "UPDATE legal_contention SET paper_id = 'S1', seq = 9 WHERE id = 'U1-L2'"),
      // ---- the references between contentions: the text of one names another of its paper, which the preparer typed
      refused("a reference to a contention that the paper does not have", EnumSet.of(Theme.REFERENCE, Theme.DANGLING_LINK), "a reference names a contention that its paper does not have",
          forbids(IllegalArgumentException.class, () -> bodyWithReferences(Set.of(new Reference(factRef(1), new ContentionRef.Factual(new FactId("U1-F9")))))),
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F2', 'U1-F9')"),
      refused("a reference from a contention that the paper does not have", EnumSet.of(Theme.REFERENCE, Theme.DANGLING_LINK), "a reference names a contention that its paper does not have",
          forbids(IllegalArgumentException.class, () -> bodyWithReferences(Set.of(new Reference(new ContentionRef.Legal(new ContentionId("U1-L9")), factRef(0))))),
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-L9', 'U1-F1')"),
      refused("a reference to a contention of another paper", EnumSet.of(Theme.REFERENCE, Theme.DANGLING_LINK), "a reference names a contention that its paper does not have",
          forbids(IllegalArgumentException.class, () -> bodyWithReferences(Set.of(new Reference(factRef(0), new ContentionRef.Factual(S.body().facts().get(0).id()))))),
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'S1-F1')"),
      refused("a contention that names itself", EnumSet.of(Theme.REFERENCE, Theme.VALUE), "CHECK constraint failed: from_id <> to_id",
          forbids(IllegalArgumentException.class, () -> new Reference(factRef(0), factRef(0))),
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-F1')"),
      refused("the same reference twice", EnumSet.of(Theme.REFERENCE, Theme.DUPLICATE_ID), "UNIQUE constraint failed: contention_reference.paper_id, contention_reference.from_id, contention_reference.to_id",
          unsayable("the references of a body are a set: each is there once"),
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F2', 'U1-F1')"),
      refused("a reference of a paper that is not there", EnumSet.of(Theme.REFERENCE, Theme.FOREIGN_KEY), "FOREIGN KEY constraint failed",
          unsayable("a reference is a component of the body of a paper, and has no paper of its own to be missing"),
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U9', 'U1-F1', 'U1-F3')"),
      reported("a contention moves to another paper and a reference of its paper names it still", EnumSet.of(Theme.REFERENCE, Theme.DANGLING_LINK), BaseStore.UNSIGNED, "v_dangling_reference",
          forbids(IllegalArgumentException.class, () -> new Body(U.body().purpose(), U.body().legal(), List.of(fact(0), fact(1)),
              U.body().denials(), U.body().links().stream().filter(l -> !l.fact().equals(fact(2).id())).toList(), U.body().verification(), U.body().inquiry(), U.body().references())),
          "DELETE FROM supports_edge WHERE fact_id = 'U1-F3'", "UPDATE factual_contention SET paper_id = 'S1', seq = 9 WHERE id = 'U1-F3'"),
      accepted("a legal contention that names a legal one, a factual one, and a factual contention that names a legal one", EnumSet.of(Theme.REFERENCE), BaseStore.UNSIGNED,
          allows(() -> bodyWithReferences(Set.of(new Reference(legalRef(1), legalRef(0)), new Reference(legalRef(1), factRef(0)), new Reference(factRef(0), legalRef(0)),
              new Reference(factRef(1), factRef(0)), new Reference(factRef(2), factRef(0))))),
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-L2', 'U1-L1')", "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-L2', 'U1-F1')",
          "INSERT INTO contention_reference (paper_id, from_id, to_id) VALUES ('U1', 'U1-F1', 'U1-L1')"),
      accepted("a paper whose contentions name none", EnumSet.of(Theme.REFERENCE), BaseStore.UNSIGNED,
          allows(() -> bodyWithReferences(Set.of())),
          "DELETE FROM contention_reference WHERE paper_id = 'U1'"),
      refused("a link whose basis is none of the three", EnumSet.of(Theme.VALUE), "CHECK constraint failed: basis IN",
          unsayable("LinkBasis has three constants"),
          "INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES ('U1-L2', 'U1-F1', 'HUNCH')"),
      accepted("a further link between two contentions of one paper", EnumSet.of(Theme.VALUE), BaseStore.UNSIGNED,
          allows(() -> bodyWith(U.body().legal(), U.body().facts(), linksPlus(new SupportsLink(legal(1).id(), fact(0).id(), LinkBasis.PROPOSED)))),
          "INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES ('U1-L2', 'U1-F1', 'PROPOSED')"),

      // ---- Rule 11(b)(4): denials, in both alternatives of the basis and in the three alternatives of a paper
      reported("a denial warranted on the evidence loses its evidence", EnumSet.of(Theme.WARRANTED_DENIAL, Theme.EMPTY_LIST), BaseStore.UNSIGNED, "v_warranted_denial_without_evidence",
          forbids(IllegalArgumentException.class, () -> new WarrantedOnEvidence(List.of())),
          "DELETE FROM denial_evidence WHERE denial_id = 'U1-D1'"),
      reported("a denial based on belief loses its identification", EnumSet.of(Theme.BELIEF_DENIAL), BaseStore.UNSIGNED, "v_belief_denial_without_identification",
          forbids(NullPointerException.class, () -> new BeliefOrLackOfInformation(null)),
          "DELETE FROM denial_identification WHERE denial_id = 'U1-D2'"),
      reported("a denial based on belief cites evidence as well", EnumSet.of(Theme.BELIEF_DENIAL), BaseStore.UNSIGNED, "v_denial_with_both_bases",
          unsayable("a DenialBasis is one of two alternatives: BeliefOrLackOfInformation has no evidence"),
          "INSERT INTO denial_evidence (denial_id, evidence_id, derivation) VALUES ('U1-D2', 'EV-PF1', NULL)"),
      reported("a denial warranted on the evidence has an identification as well", EnumSet.of(Theme.WARRANTED_DENIAL), BaseStore.UNSIGNED, "v_denial_with_both_bases",
          unsayable("a DenialBasis is one of two alternatives: WarrantedOnEvidence has no identification"),
          "INSERT INTO denial_identification (denial_id, what) VALUES ('U1-D1', 'a thing')"),
      refused("a denial whose basis is neither of the two", EnumSet.of(Theme.WARRANTED_DENIAL, Theme.BELIEF_DENIAL), "CHECK constraint failed: basis IN",
          unsayable("DenialBasis is sealed: WarrantedOnEvidence or BeliefOrLackOfInformation"),
          "UPDATE denial SET basis = 'GUESS' WHERE id = 'U1-D1'"),
      refused("a denial that denies nothing in particular", EnumSet.of(Theme.WARRANTED_DENIAL, Theme.VALUE), "CHECK constraint failed: length(trim(denies)) > 0",
          forbids(IllegalArgumentException.class, () -> new Denial(firstDenial().id(), s("  "), firstDenial().basis())),
          "UPDATE denial SET denies = '  ' WHERE id = 'U1-D1'"),
      reported("a paper that lists denials states that it denies none", EnumSet.of(Theme.NO_DENIALS_STATED), BaseStore.UNSIGNED, "v_denials_ambiguous",
          unsayable("Denials is one of None, NoneStated and Some"),
          "UPDATE paper SET denials_statement = 'This paper denies no factual contention.' WHERE id = 'U1'"),
      refused("a paper that states that it denies none and says nothing", EnumSet.of(Theme.NO_DENIALS_STATED, Theme.VALUE), "CHECK constraint failed: denials_statement IS NULL OR",
          forbids(IllegalArgumentException.class, () -> new Denials.NoneStated(s("  "))),
          "UPDATE paper SET denials_statement = '  ' WHERE id = 'N1'"),
      accepted("a paper states that it denies none once its denials are gone", EnumSet.of(Theme.NO_DENIALS_STATED), BaseStore.UNSIGNED,
          allows(() -> new Body(U.body().purpose(), U.body().legal(), U.body().facts(), new Denials.NoneStated(s("This paper denies no factual contention.")), U.body().links(),
              U.body().verification())),
          "DELETE FROM denial_evidence WHERE denial_id = 'U1-D1'", "DELETE FROM denial_identification WHERE denial_id = 'U1-D2'",
          "DELETE FROM denial WHERE paper_id = 'U1'", "UPDATE paper SET denials_statement = 'This paper denies no factual contention.' WHERE id = 'U1'"),

      // ---- Rule 11(b), lead-in: the signer's account of the inquiry
      refused("a paper whose account of the inquiry says nothing", EnumSet.of(Theme.VALUE), "CHECK constraint failed: inquiry_text IS NULL OR length(trim(inquiry_text)) > 0",
          forbids(IllegalArgumentException.class, () -> new Body(N.body().purpose(), N.body().legal(), N.body().facts(), N.body().denials(), N.body().links(), N.body().verification(),
              Optional.of(s("  ")), N.body().references())),
          "UPDATE paper SET inquiry_text = '  ' WHERE id = 'N1'"),
      accepted("a paper that gives an account of the inquiry", EnumSet.of(Theme.VALUE), BaseStore.SMALLEST,
          allows(() -> new Body(N.body().purpose(), N.body().legal(), N.body().facts(), N.body().denials(), N.body().links(), N.body().verification(),
              Optional.of(s("The signer read the record.")), N.body().references())),
          "UPDATE paper SET inquiry_text = 'The signer read the record.' WHERE id = 'N1'"),
      accepted("a paper that gives no account of the inquiry", EnumSet.of(Theme.VALUE), BaseStore.UNSIGNED,
          allows(() -> new Body(U.body().purpose(), U.body().legal(), U.body().facts(), U.body().denials(), U.body().links(), U.body().verification(), Optional.empty(), U.body().references())),
          "UPDATE paper SET inquiry_text = NULL WHERE id = 'U1'"),

      // ---- Rule 11(b), lead-in: the court that the paper is presented to, if it names one
      refused("a paper whose court says nothing", EnumSet.of(Theme.VALUE), "CHECK constraint failed: court IS NULL OR length(trim(court)) > 0",
          forbids(IllegalArgumentException.class, () -> new Court(" ")),
          "UPDATE paper SET court = ' ' WHERE id = 'N1'"),
      accepted("a paper that names a court", EnumSet.of(Theme.VALUE), BaseStore.SMALLEST,
          allows(() -> new Header(N.header().id(), N.header().category(), N.header().title(), Optional.of(new Court("The fixture court")), N.header().matter(), N.header().proponent(), N.header().date())),
          "UPDATE paper SET court = 'The fixture court' WHERE id = 'N1'"),
      accepted("a paper that names no court", EnumSet.of(Theme.VALUE), BaseStore.UNSIGNED,
          allows(() -> new Header(U.header().id(), U.header().category(), U.header().title(), Optional.empty(), U.header().matter(), U.header().proponent(), U.header().date())),
          "UPDATE paper SET court = NULL WHERE id = 'U1'"),

      // ---- Rule 11(d): the scope, and the header of a paper
      refused("a paper recategorised as a discovery request", EnumSet.of(Theme.SCOPE), "outside the scope of the regime (Rule 11(d))",
          forbids(IllegalArgumentException.class, () -> UnsignedPaper.draft(new Frcp11(), headerOf(N, PaperCategory.DISCOVERY_REQUEST), N.body())),
          "UPDATE paper SET category = 'DISCOVERY_REQUEST' WHERE id = 'N1'"),
      refused("a paper of a discovery category is stored", EnumSet.of(Theme.SCOPE), "outside the scope of the regime (Rule 11(d))",
          forbids(IllegalArgumentException.class, () -> UnsignedPaper.draft(new Frcp11(), headerOf(N, PaperCategory.DISCOVERY_RESPONSE), N.body())),
          Templates.of("paper").insert(Map.of("category", "'DISCOVERY_RESPONSE'"))),
      accepted("a paper recategorised within the scope of the rule", EnumSet.of(Theme.SCOPE), BaseStore.SMALLEST,
          allows(() -> UnsignedPaper.draft(new Frcp11(), headerOf(N, PaperCategory.PLEADING), N.body())),
          "UPDATE paper SET category = 'PLEADING' WHERE id = 'N1'"),
      refused("a paper presented under a regime that does not exist", EnumSet.of(Theme.FOREIGN_KEY), "FOREIGN KEY constraint failed",
          forbids(NoSuchElementException.class, () -> RegimeCatalogue.standard().find("FRCP 12").orElseThrow()),
          "UPDATE paper SET regime_id = 'FRCP 12' WHERE id = 'N1'"),
      // ---- regimes are data, several may bind one paper, and a capability is optional
      accepted("a regime that has no safe harbor", EnumSet.of(Theme.REGIME), BaseStore.UNSIGNED,
          allows(() -> assertEquals(OptionalInt.empty(), new PaperToRows(RegimeCatalogue.standard()).regime("R9", new TestRegimes.Plain()).regime().safeHarborDays())),
          "INSERT INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) VALUES ('R9', 'ANY', NULL, 'SECONDARY_ONLY')"),
      refused("a regime whose safe harbor is no days", EnumSet.of(Theme.REGIME, Theme.VALUE), "CHECK constraint failed: safe_harbor_days IS NULL OR",
          forbids(UnstorablePaperException.class, () -> new PaperToRows(RegimeCatalogue.standard()).regime("R9", new TestRegimes.NoDaysHarbor())),
          "INSERT INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) VALUES ('R9', 'ANY', 0, 'SECONDARY_ONLY')"),
      refused("a paper of a discovery category under the regime that both rules bind", EnumSet.of(Theme.REGIME, Theme.SCOPE), "outside the scope of the regime (Rule 11(d))",
          forbids(IllegalArgumentException.class, () -> UnsignedPaper.draft(new Frcp11AndCcp1287(), headerOf(N, PaperCategory.DISCOVERY_MOTION), N.body())),
          then(regimeSql(BOTH, new Frcp11AndCcp1287()), Templates.of("paper").insert(Map.of("regime_id", "'" + BOTH + "'", "category", "'DISCOVERY_MOTION'")))),
      refused("a paper of a category that only one of the two rules excludes, under the regime that both rules bind", EnumSet.of(Theme.REGIME, Theme.SCOPE),
          "outside the scope of the regime (Rule 11(d))",
          forbids(IllegalArgumentException.class, () -> UnsignedPaper.draft(new Frcp11AndCcp1287(), headerOf(N, PaperCategory.DISCLOSURE), N.body())),
          then(regimeSql(BOTH, new Frcp11AndCcp1287()), Templates.of("paper").insert(Map.of("regime_id", "'" + BOTH + "'", "category", "'DISCLOSURE'")))),
      accepted("a paper of a governed category under the regime that both rules bind", EnumSet.of(Theme.REGIME, Theme.SCOPE), BaseStore.SMALLEST,
          allows(() -> UnsignedPaper.draft(new Frcp11AndCcp1287(), headerOf(N, PaperCategory.PLEADING), N.body())),
          then(regimeSql(BOTH, new Frcp11AndCcp1287()), "UPDATE paper SET regime_id = '" + BOTH + "', category = 'PLEADING' WHERE id = 'N1'")),
      refused("a paper moved to the regime that both rules bind, in a category that it excludes", EnumSet.of(Theme.REGIME, Theme.SCOPE), "outside the scope of the regime (Rule 11(d))",
          forbids(IllegalArgumentException.class, () -> UnsignedPaper.draft(new Frcp11AndCcp1287(), headerOf(N, PaperCategory.DISCOVERY_REQUEST), N.body())),
          then(regimeSql(BOTH, new Frcp11AndCcp1287()), "UPDATE paper SET category = 'DISCOVERY_REQUEST', regime_id = '" + BOTH + "' WHERE id = 'N1'")),
      refused("a paper dated on a month that does not exist", EnumSet.of(Theme.VALUE), "CHECK constraint failed: date(doc_date) IS doc_date",
          forbids(DateTimeException.class, () -> LocalDate.of(2000, 13, 1)),
          "UPDATE paper SET doc_date = '2000-13-01' WHERE id = 'N1'"),
      refused("a paper whose id is not an id", EnumSet.of(Theme.VALUE), "CHECK constraint failed: id GLOB",
          forbids(IllegalArgumentException.class, () -> new PaperId("a b")),
          Templates.of("paper").insert(Map.of("id", "'a b'"))),
      refused("a paper with no title", EnumSet.of(Theme.VALUE), "CHECK constraint failed: length(trim(title)) > 0",
          forbids(IllegalArgumentException.class, () -> s("  ")),
          "UPDATE paper SET title = '  ' WHERE id = 'N1'"));

  // ------------------------------------------------------------------------------------------------ the verdicts

  private static boolean modelForbids(Defect defect) {
    return switch (defect.model()) {
      case Unsayable unsayable -> true;
      case Allows allows -> {
        allows.construction().run();   // an exception here is a mistake in the case, and fails the test
        yield false;
      }
      case Forbids forbids -> {
        try {
          forbids.construction().run();
          yield false;
        } catch (RuntimeException e) {
          if (!forbids.by().isInstance(e))
            throw new AssertionError("'" + defect.what() + "': the construction failed with " + e + ", not with " + forbids.by().getSimpleName() + ": the case is mis-stated", e);
          yield true;
        }
      }
    };
  }

  private record Verdict(Database database, String detail) { }

  private static Verdict databaseVerdict(TestStore store, Defect defect) throws SQLException {
    try {
      store.execute(defect.sql());
    } catch (SQLException e) {
      return new Verdict(Database.REFUSES, e.getMessage());
    }
    List<String> views = store.violatingViews();
    return views.isEmpty() ? new Verdict(Database.ACCEPTS, "") : new Verdict(Database.REPORTS, String.join(",", views));
  }

  /** What the loader throws for a paper, or nothing if it loads it. */
  private static CorruptStoreException loadFailure(TestStore store, PaperId id) {
    try {
      assertTrue(store.repository().find(id).isPresent(), "the paper " + id + " is stored");
      return null;
    } catch (CorruptStoreException e) {
      return e;
    }
  }

  @TestFactory
  Stream<DynamicTest> theDatabaseAndTheModelForbidTheSameThings() {
    List<DynamicTest> tests = new ArrayList<>();
    for (Defect defect : DEFECTS) {
      tests.add(dynamicTest(defect.what(), () -> {
        TestStore store = base.copyIn(shared);
        Verdict database = databaseVerdict(store, defect);

        // the database gives the verdict the case expects, and for the reason the case names
        assertEquals(defect.database(), database.database(), "the database's verdict: " + database.detail());
        switch (defect.database()) {
          case REFUSES -> assertTrue(database.detail().contains(defect.detail()), "refused, but not by '" + defect.detail() + "': " + database.detail());
          case REPORTS -> assertEquals(defect.detail(), database.detail());
          case ACCEPTS -> { }
        }

        // the model forbids it exactly when the database refuses or reports it
        assertEquals(defect.database() != Database.ACCEPTS, modelForbids(defect), "the model's verdict, against the database's: " + defect.database());

        // where the database took the rows, the loader refuses them exactly when a view reports them
        CorruptStoreException loaded = loadFailure(store, new PaperId(defect.paper()));
        if (defect.database() == Database.REPORTS) assertInstanceOf(CorruptStoreException.class, loaded, "the loader, on rows that a view reports");
        else assertNull(loaded, "the loader, on rows that the database accepts or never took");

        // rows that the database refused are not there: every stored paper is as it was stored
        if (defect.database() == Database.REFUSES) {
          assertEquals(List.of(), store.violatingViews());
          assertEquals(U, store.repository().find(new PaperId(BaseStore.UNSIGNED)).orElseThrow());
          assertEquals(S, store.repository().find(new PaperId(BaseStore.SIGNED)).orElseThrow());
          assertEquals(N, store.repository().find(new PaperId(BaseStore.SMALLEST)).orElseThrow());
        }
      }));
    }
    return tests.stream();
  }

  // ------------------------------------------------------------------------------------------------ coverage

  @Test
  void thereAreAtLeastTwelveSeededDefectsAndTheyCoverWhatTheProjectNeeds() {
    assertTrue(DEFECTS.size() >= 12, "defects: " + DEFECTS.size());
    Set<Theme> covered = EnumSet.noneOf(Theme.class);
    DEFECTS.forEach(d -> covered.addAll(d.themes()));
    assertEquals(EnumSet.allOf(Theme.class), covered, "a theme with no defect");
    // every kind of verdict is in play: a suite in which everything is refused would agree with a database that refuses everything
    for (Database verdict : Database.values()) assertTrue(DEFECTS.stream().anyMatch(d -> d.database() == verdict), "no case that the database " + verdict);
    assertTrue(DEFECTS.stream().anyMatch(d -> d.model() instanceof Allows), "no control that the model allows");
    assertTrue(DEFECTS.stream().anyMatch(d -> d.model() instanceof Forbids), "no defect that a constructor of the model refuses");
    assertTrue(DEFECTS.stream().anyMatch(d -> d.model() instanceof Unsayable), "no defect that the types cannot say");
    assertEquals(DEFECTS.size(), DEFECTS.stream().map(Defect::what).distinct().count(), "every defect is named once");
  }
}
