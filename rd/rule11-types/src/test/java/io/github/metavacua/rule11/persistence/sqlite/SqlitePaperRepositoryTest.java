package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.denial.WarrantedOnEvidence;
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
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.LinkBasis;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.SupportsLink;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.TestRegimes;
import io.github.metavacua.rule11.domain.regime.Ccp1287;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Frcp11AndCcp1287;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.persistence.row.CorruptStoreException;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.EvidenceLinks;
import io.github.metavacua.rule11.support.Fixtures;

/** The adapter against a real SQLite file that has the real schema: what is saved is found again, equal, and what cannot be stored is refused whole. */
class SqlitePaperRepositoryTest {

  @TempDir
  Path dir;

  private static Statement s(String text) {
    return Statement.of(text);
  }

  private static final String[] TABLES = {"regime", "regime_excluded_category", "paper", "signer", "signature", "affidavit", "authority", "evidence", "legal_contention",
      "warrant", "warrant_authority", "factual_contention", "fact_evidence", "identification", "supports_edge", "contention_reference", "denial", "denial_evidence", "denial_identification"};

  private static int rowsInAllTables(TestStore store) throws SQLException {
    int total = 0;
    for (String table : TABLES) total += store.count("SELECT count(*) FROM " + table);
    return total;
  }

  // ------------------------------------------------------------------------------------------------ (a) round trips

  @Test
  void everyKindOfPaperIsFoundAgainEqual() {
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    UnsignedPaper<Frcp11> paper = Fixtures.everyKind();
    repository.save(paper);
    Paper<? extends Regime> found = repository.find(paper.id()).orElseThrow();
    assertEquals(paper, found);
    assertInstanceOf(UnsignedPaper.class, found);
  }

  @Test
  void aSignedPaperIsFoundAgainSignedAndEqual() {
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    SignedPaper<Frcp11> paper = Fixtures.signed(Fixtures.everyKind());
    repository.save(paper);
    Paper<? extends Regime> found = repository.find(paper.id()).orElseThrow();
    assertEquals(paper, found);
    assertInstanceOf(SignedPaper.class, found);
    assertEquals(paper.signature(), ((SignedPaper<?>) found).signature());
  }

  @Test
  void theSmallestPaperIsFoundAgainEqual() {
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    UnsignedPaper<Frcp11> paper = Fixtures.smallest();
    repository.save(paper);
    assertEquals(paper, repository.find(paper.id()).orElseThrow());
  }

  @Test
  void papersThatUseTheRestOfTheModelAreFoundAgainEqual() {
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    List<Paper<Frcp11>> papers = List.of(PersistenceFixtures.rich(), PersistenceFixtures.unsigned("PU"), PersistenceFixtures.signed("PS"), PersistenceFixtures.smallest("PN"));
    for (Paper<Frcp11> paper : papers) repository.save(paper);
    for (Paper<Frcp11> paper : papers) assertEquals(paper, repository.find(paper.id()).orElseThrow(), "paper " + paper.id());
  }

  @Test
  void aDenialThatCitesEvidenceThatNoContentionCitesIsFoundAgainWithIt() {
    // the evidence of a paper is what its contentions cite and what its denials cite; the other fixtures have no item that only a denial cites
    EvidenceItem only = new EvidenceItem(new EvidenceId("EV-DEN1"), EvidenceKind.COMPILED_FINDINGS, s("the evidence that only a denial cites"), URI.create("evidence/fixture-denial.md"), Optional.empty(),
        Optional.empty(), Optional.empty(), true);
    Denial denial = new Denial(new DenialId("DN-D1"), s("The only denial rests on evidence that no contention cites."), new WarrantedOnEvidence(List.of(EvidenceLinks.of(only))));
    UnsignedPaper<Frcp11> small = Fixtures.smallest();
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), small.header().retitled(new PaperId("DN"), s("A paper")),
        new Body(small.body().purpose(), List.of(), List.of(), new Denials.Some(List.of(denial)), List.of(), small.body().verification()));
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    repository.save(paper);
    assertEquals(paper, repository.find(paper.id()).orElseThrow());
  }

  @Test
  void aDenialKeepsTheDerivationOfItsEvidenceAndEveryDetailThatTheSignerStates() {
    // in the other fixtures no denial derives its evidence, and every denial that rests on belief leaves its plan unstated: nothing else would show these columns
    EvidenceItem item = new EvidenceItem(new EvidenceId("EV-DEN2"), EvidenceKind.WEB_PAGE, s("the page that a denial derives"), URI.create("https://example.invalid/denial-page"), Optional.of("section 2"),
        Optional.of(LocalDate.of(2000, 3, 4)), Optional.empty(), false);
    Denial derived = new Denial(new DenialId("DK-D1"), s("The first denial rests on evidence that a query derives."),
        new WarrantedOnEvidence(List.of(new EvidenceLink(item, Optional.of(s("SELECT 1 (a placeholder query)"))))));
    Denial stated = new Denial(new DenialId("DK-D2"), s("The second denial rests on belief, and says why and how."),
        new BeliefOrLackOfInformation(s("what the signer cannot know")));
    Denial planOnly = new Denial(new DenialId("DK-D3"), s("The third denial rests on belief, and says how only."),
        new BeliefOrLackOfInformation(s("something else that the signer cannot know")));
    UnsignedPaper<Frcp11> small = Fixtures.smallest();
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), small.header().retitled(new PaperId("DK"), s("A paper")),
        new Body(small.body().purpose(), List.of(), List.of(), new Denials.Some(List.of(derived, stated, planOnly)), List.of(), small.body().verification()));
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    repository.save(paper);
    assertEquals(paper, repository.find(paper.id()).orElseThrow());
  }

  @Test
  void aPaperWhoseListsAreNotInTheOrderOfTheirNumbersKeepsItsOrder() {
    UnsignedPaper<Frcp11> ordered = PersistenceFixtures.unsigned("PO");
    Body body = ordered.body();
    Body reversed = new Body(body.purpose(), body.legal().reversed(), body.facts().reversed(), body.denials(), body.links().reversed(), body.verification());
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), ordered.header(), reversed);
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    repository.save(paper);
    assertEquals(paper, repository.find(paper.id()).orElseThrow());
  }

  @Test
  void aPaperThatIsNotStoredIsNotFound() {
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    repository.save(Fixtures.smallest());
    assertEquals(Optional.empty(), repository.find(new PaperId("NOPE")));
  }

  @Test
  void whatIsFoundIsTheSameWhicheverStoreItCameFrom() throws SQLException {
    TestStore first = TestStore.in(dir);
    SignedPaper<Frcp11> paper = Fixtures.signed(Fixtures.everyKind());
    first.repository().save(paper);
    Paper<? extends Regime> once = first.repository().find(paper.id()).orElseThrow();
    SqlitePaperRepository second = TestStore.in(dir).repository();
    second.save(once);
    assertEquals(once, second.find(paper.id()).orElseThrow());
    assertEquals(paper, once);
  }

  // ------------------------------------------------------------------------------------------------ no overwrite, and all or nothing

  @Test
  void aPaperThatIsAlreadyStoredIsNotOverwritten() throws SQLException {
    TestStore store = TestStore.in(dir);
    SqlitePaperRepository repository = store.repository();
    UnsignedPaper<Frcp11> paper = Fixtures.everyKind();
    repository.save(paper);
    int rows = rowsInAllTables(store);

    UnsignedPaper<Frcp11> other = Fixtures.smallest();
    UnsignedPaper<Frcp11> sameId = UnsignedPaper.draft(new Frcp11(), other.header().retitled(paper.id(), s("Another title")), other.body());
    assertThrows(DuplicatePaperException.class, () -> repository.save(sameId));
    assertThrows(DuplicatePaperException.class, () -> repository.save(paper));

    assertEquals(rows, rowsInAllTables(store), "the failed saves changed nothing");
    assertEquals(paper, repository.find(paper.id()).orElseThrow());
  }

  @Test
  void aSaveThatFailsHalfWayLeavesNothing() throws SQLException {
    TestStore store = TestStore.in(dir);
    store.execute("CREATE TRIGGER refuse_denial_identification BEFORE INSERT ON denial_identification BEGIN SELECT RAISE(ABORT, 'refused for the test'); END");
    SqlitePaperRepository repository = store.repository();
    UnsignedPaper<Frcp11> paper = PersistenceFixtures.unsigned("PA");

    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> repository.save(paper));
    assertTrue(refused.getMessage().contains("refused for the test"), refused.getMessage());

    assertEquals(0, rowsInAllTables(store), "the rows written before the failure were rolled back, the regime among them");
    assertEquals(Optional.empty(), repository.find(paper.id()));
  }

  @Test
  void aSaveThatFailsHalfWayDoesNotTouchWhatWasStoredBefore() throws SQLException {
    TestStore store = TestStore.in(dir);
    SqlitePaperRepository repository = store.repository();
    repository.save(PersistenceFixtures.unsigned("PB"));
    int rows = rowsInAllTables(store);
    store.execute("CREATE TRIGGER refuse_edges BEFORE INSERT ON supports_edge BEGIN SELECT RAISE(ABORT, 'refused for the test'); END");

    assertThrows(UnstorablePaperException.class, () -> repository.save(PersistenceFixtures.signed("PC")));

    assertEquals(rows, rowsInAllTables(store));
    assertEquals(Optional.empty(), repository.find(new PaperId("PC")));
    assertEquals(PersistenceFixtures.unsigned("PB"), repository.find(new PaperId("PB")).orElseThrow());
  }

  // ------------------------------------------------------------------------------------------------ what papers share

  @Test
  void papersShareTheAuthoritiesAndTheEvidenceThatTheyCiteByTheSameId() throws SQLException {
    TestStore store = TestStore.in(dir);
    SqlitePaperRepository repository = store.repository();
    repository.save(PersistenceFixtures.unsigned("PD"));
    repository.save(PersistenceFixtures.signed("PE"));
    assertEquals(2, store.count("SELECT count(*) FROM authority"));
    assertEquals(2, store.count("SELECT count(*) FROM evidence"));
    assertEquals(1, store.count("SELECT count(*) FROM regime"));
    assertEquals(5, store.count("SELECT count(*) FROM regime_excluded_category"));
    assertEquals(PersistenceFixtures.unsigned("PD"), repository.find(new PaperId("PD")).orElseThrow());
    assertEquals(PersistenceFixtures.signed("PE"), repository.find(new PaperId("PE")).orElseThrow());
  }

  @Test
  void aPaperThatGivesAStoredEvidenceIdOtherContentIsRefusedWhole() throws SQLException {
    TestStore store = TestStore.in(dir);
    SqlitePaperRepository repository = store.repository();
    repository.save(PersistenceFixtures.unsigned("PF"));
    int rows = rowsInAllTables(store);

    EvidenceItem changed = new EvidenceItem(PersistenceFixtures.PAGE.id(), EvidenceKind.WEB_PAGE, s("the same id, another description"),
        PersistenceFixtures.PAGE.source(), Optional.empty(), PersistenceFixtures.PAGE.retrieved(), PersistenceFixtures.PAGE.digest(), false);
    UnsignedPaper<Frcp11> small = Fixtures.smallest();
    FactualContention fact = new FactualContention(new FactId("PG-F1"), 1, s("A fact."), new Evidenced(List.of(EvidenceLinks.of(changed))));
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), small.header().retitled(new PaperId("PG"), s("A paper")),
        new Body(small.body().purpose(), List.of(), List.of(fact), new Denials.None(), List.of(), small.body().verification()));

    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> repository.save(paper));
    assertTrue(refused.getMessage().contains("EV-PF1"), refused.getMessage());
    assertEquals(rows, rowsInAllTables(store));
  }

  @Test
  void aPaperThatGivesAStoredAuthorityIdOtherContentIsRefusedWhole() throws SQLException {
    TestStore store = TestStore.in(dir);
    SqlitePaperRepository repository = store.repository();
    repository.save(PersistenceFixtures.unsigned("PH"));
    int rows = rowsInAllTables(store);

    Authority changed = new Authority(PersistenceFixtures.STATUTE.id(), PersistenceFixtures.STATUTE.kind(), "another citation", Optional.empty());
    LegalContention contention = new LegalContention(new ContentionId("PI-L1"), 1, ContentionKind.CLAIM, Optional.empty(), s("A claim."), List.of(new ExistingLaw(List.of(changed))));
    UnsignedPaper<Frcp11> small = Fixtures.smallest();
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), small.header().retitled(new PaperId("PI"), s("A paper")),
        new Body(small.body().purpose(), List.of(contention), List.of(), new Denials.None(), List.of(), small.body().verification()));

    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> repository.save(paper));
    assertTrue(refused.getMessage().contains("AU-PF1"), refused.getMessage());
    assertEquals(rows, rowsInAllTables(store));
  }

  @Test
  void aStoredRegimeThatIsNotTheRegimeThePaperNamesIsRefusedWhole() throws SQLException {
    TestStore store = TestStore.in(dir);
    store.execute("INSERT INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) VALUES ('FRCP 11', 'ANY', 14, 'PRIMARY_TEXT')");   // 14 days, not 21
    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> store.repository().save(Fixtures.smallest()));
    assertTrue(refused.getMessage().contains("FRCP 11"), refused.getMessage());
    assertEquals(1, rowsInAllTables(store), "only the regime that was there");

    TestStore withoutScope = TestStore.in(dir);
    withoutScope.execute("INSERT INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) VALUES ('FRCP 11', 'ANY', 21, 'PRIMARY_TEXT')");   // the rule's scope is missing
    assertThrows(UnstorablePaperException.class, () -> withoutScope.repository().save(Fixtures.smallest()));
    assertEquals(1, rowsInAllTables(withoutScope));
  }

  @Test
  void aRegimeThatTheStoreSilentlyDeclinesToTakeIsRefusedNotIgnored() throws SQLException {
    // INSERT OR IGNORE skips a row that breaks a CHECK without a word: a schema that does not allow 21 days has none of the regime, and the paper must not go on without it
    String schema = TestStore.schema().replace("safe_harbor_days > 0", "safe_harbor_days > 100");
    assertTrue(!schema.equals(TestStore.schema()), "the schema text has the condition this test changes");
    TestStore store = TestStore.in(dir, schema);
    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> store.repository().save(Fixtures.smallest()));
    assertTrue(refused.getMessage().contains("FRCP 11"), refused.getMessage());
    assertEquals(0, rowsInAllTables(store));
  }

  @Test
  void aStoredRegimeThatIsThePaperRegimeIsReusedNotWrittenAgain() throws SQLException {
    TestStore store = TestStore.in(dir);
    store.repository().save(Fixtures.smallest());
    store.repository().save(PersistenceFixtures.smallest("RB"));
    assertEquals(1, store.count("SELECT count(*) FROM regime"));
    assertEquals(5, store.count("SELECT count(*) FROM regime_excluded_category"));
  }

  @Test
  void aSecondPaperThatReusesAContentionIdIsRefusedWhole() throws SQLException {
    TestStore store = TestStore.in(dir);
    SqlitePaperRepository repository = store.repository();
    UnsignedPaper<Frcp11> first = PersistenceFixtures.unsigned("PJ");
    repository.save(first);
    int rows = rowsInAllTables(store);

    // restrictedTo makes another paper of the same record: its contentions keep their ids, and the store identifies a contention by its id alone
    UnsignedPaper<Frcp11> essay = first.restrictedTo(new PaperId("PK"), s("An essay"), Set.of(new FactId("PJ-F1")));
    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> repository.save(essay));
    assertTrue(refused.getMessage().contains("UNIQUE"), refused.getMessage());
    assertEquals(rows, rowsInAllTables(store));
  }

  // ------------------------------------------------------------------------------------------------ regimes: several may bind one paper, and a capability is optional

  private static <R extends Regime> UnsignedPaper<R> under(R regime, String id) {
    UnsignedPaper<Frcp11> basis = PersistenceFixtures.unsigned(id);
    return UnsignedPaper.draft(regime, basis.header(), basis.body());
  }

  @Test
  void aPaperUnderEachOfTheStandardRegimesIsFoundAgainEqualUnderThatRegime() throws SQLException {
    TestStore store = TestStore.in(dir);
    SqlitePaperRepository repository = store.repository();
    UnsignedPaper<Frcp11> rule = under(new Frcp11(), "RG1");
    UnsignedPaper<Ccp1287> california = under(new Ccp1287(), "RG2");
    UnsignedPaper<Frcp11AndCcp1287> both = under(new Frcp11AndCcp1287(), "RG3");
    SignedPaper<Frcp11AndCcp1287> bothSigned = under(new Frcp11AndCcp1287(), "RG4").sign(PersistenceFixtures.signed("RG4X").signature());
    for (Paper<? extends Regime> paper : List.of(rule, california, both, bothSigned)) repository.save(paper);

    assertEquals(rule, repository.find(rule.id()).orElseThrow());
    assertEquals(california, repository.find(california.id()).orElseThrow());
    assertEquals(both, repository.find(both.id()).orElseThrow());
    assertEquals(bothSigned, repository.find(bothSigned.id()).orElseThrow());
    assertEquals(new Frcp11AndCcp1287(), repository.find(both.id()).orElseThrow().regime(), "the regime that both rules bind is a regime of its own, a row");
    assertEquals(List.of(List.of("CCP 128.7", "PRIMARILY", "21", "SECONDARY_ONLY"), List.of("FRCP 11", "ANY", "21", "PRIMARY_TEXT"),
        List.of("FRCP 11 + CCP 128.7", "ANY", "21", "SECONDARY_ONLY")), store.rows("SELECT id, improper_purpose_scope, safe_harbor_days, source_status FROM regime ORDER BY id"));
    assertEquals(15, store.count("SELECT count(*) FROM regime_excluded_category"), "five categories for each of the three regimes");
    assertEquals(List.of(), store.violatingViews());
  }

  @Test
  void aPaperUnderARegimeThatHasNoSafeHarborIsStoredWithNullAndFoundAgain() throws SQLException {
    TestStore store = TestStore.in(dir);
    RegimeCatalogue catalogue = RegimeCatalogue.of(Map.of("PLAIN", new TestRegimes.Plain(), "RULE WITHOUT HARBOR", new TestRegimes.ExcludesNothing(),
        "FORTNIGHT", new TestRegimes.FortnightHarbor()));
    SqlitePaperRepository repository = new SqlitePaperRepository(store.url(), catalogue);
    UnsignedPaper<TestRegimes.Plain> plain = under(new TestRegimes.Plain(), "RH1");
    UnsignedPaper<TestRegimes.ExcludesNothing> rule = under(new TestRegimes.ExcludesNothing(), "RH2");
    UnsignedPaper<TestRegimes.FortnightHarbor> fortnight = under(new TestRegimes.FortnightHarbor(), "RH3");
    repository.save(plain);
    repository.save(rule);
    repository.save(fortnight);

    assertEquals(plain, repository.find(plain.id()).orElseThrow());
    assertEquals(rule, repository.find(rule.id()).orElseThrow());
    assertEquals(fortnight, repository.find(fortnight.id()).orElseThrow());
    assertEquals(List.of(List.of("FORTNIGHT", "14"), List.of("PLAIN", "NULL"), List.of("RULE WITHOUT HARBOR", "NULL")),
        store.rows("SELECT id, coalesce(safe_harbor_days, 'NULL') FROM regime ORDER BY id"), "a capability that a regime lacks is NULL, and a regime that has it is not refused for it");
  }

  @Test
  void aRegimeThatTheCatalogueDoesNotKnowCannotBeStoredAndAMapMakesAnyRegimeKnown() {
    TestStore store = TestStore.in(dir);
    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> store.repository().save(under(new TestRegimes.Plain(), "RI1")));
    assertTrue(refused.getMessage().contains("does not know"), refused.getMessage());
    SqlitePaperRepository known = new SqlitePaperRepository(store.url(), RegimeCatalogue.of(Map.of("PLAIN", new TestRegimes.Plain())));
    known.save(under(new TestRegimes.Plain(), "RI2"));
    assertEquals(new TestRegimes.Plain(), known.find(new PaperId("RI2")).orElseThrow().regime());
    assertThrows(CorruptStoreException.class, () -> store.repository().find(new PaperId("RI2")), "a store whose catalogue does not know the regime refuses the paper it holds");
  }

  @Test
  void aStoredRegimeThatHasASafeHarborWhereThePapersRegimeHasNoneIsRefusedWhole() throws SQLException {
    TestStore store = TestStore.in(dir);
    store.execute("INSERT INTO regime (id, improper_purpose_scope, safe_harbor_days, source_status) VALUES ('PLAIN', 'ANY', 21, 'SECONDARY_ONLY')");
    SqlitePaperRepository repository = new SqlitePaperRepository(store.url(), RegimeCatalogue.of(Map.of("PLAIN", new TestRegimes.Plain())));
    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> repository.save(under(new TestRegimes.Plain(), "RJ1")));
    assertTrue(refused.getMessage().contains("PLAIN"), refused.getMessage());
    assertEquals(1, rowsInAllTables(store), "only the regime that was there");
  }

  // ------------------------------------------------------------------------------------------------ what the store cannot hold

  private static UnsignedPaper<Frcp11> withBody(String id, Body body) {
    return UnsignedPaper.draft(new Frcp11(), Fixtures.smallest().header().retitled(new PaperId(id), s("A paper")), body);
  }

  private static Body bodyWith(List<LegalContention> legal, List<FactualContention> facts, List<SupportsLink> links) {
    return new Body(Fixtures.smallest().body().purpose(), legal, facts, new Denials.None(), links, Fixtures.smallest().body().verification());
  }

  private void assertUnstorable(UnsignedPaper<Frcp11> paper, String mentions) throws SQLException {
    TestStore store = TestStore.in(dir);
    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> store.repository().save(paper));
    assertTrue(refused.getMessage().contains(mentions), refused.getMessage());
    assertEquals(0, rowsInAllTables(store));
  }

  @Test
  void twoDifferentItemsOfEvidenceWithOneIdInOnePaperAreRefused() throws SQLException {
    EvidenceItem other = new EvidenceItem(PersistenceFixtures.PAGE.id(), EvidenceKind.WEB_PAGE, s("another"), URI.create("https://example.invalid/other"), Optional.empty(), Optional.empty(), Optional.empty(), false);
    FactualContention a = new FactualContention(new FactId("UA-F1"), 1, s("A."), new Evidenced(List.of(EvidenceLinks.of(PersistenceFixtures.PAGE))));
    FactualContention b = new FactualContention(new FactId("UA-F2"), 2, s("B."), new Evidenced(List.of(EvidenceLinks.of(other))));
    assertUnstorable(withBody("UA", bodyWith(List.of(), List.of(a, b), List.of())), "EV-PF1");
  }

  @Test
  void twoDifferentAuthoritiesWithOneIdInOnePaperAreRefused() throws SQLException {
    Authority other = new Authority(PersistenceFixtures.STATUTE.id(), PersistenceFixtures.STATUTE.kind(), "another citation", Optional.empty());
    LegalContention a = new LegalContention(new ContentionId("UB-L1"), 1, ContentionKind.CLAIM, Optional.empty(), s("A."), List.of(new ExistingLaw(List.of(PersistenceFixtures.STATUTE))));
    LegalContention b = new LegalContention(new ContentionId("UB-L2"), 2, ContentionKind.CLAIM, Optional.empty(), s("B."), List.of(new ExistingLaw(List.of(other))));
    assertUnstorable(withBody("UB", bodyWith(List.of(a, b), List.of(), List.of())), "AU-PF1");
  }

  @Test
  void theSameAuthorityTwiceInOneWarrantIsRefused() throws SQLException {
    LegalContention twice = new LegalContention(new ContentionId("UC-L1"), 1, ContentionKind.CLAIM, Optional.empty(), s("A."),
        List.of(new ExistingLaw(List.of(PersistenceFixtures.STATUTE, PersistenceFixtures.STATUTE))));
    assertUnstorable(withBody("UC", bodyWith(List.of(twice), List.of(), List.of())), "twice");
    LegalContention anchored = new LegalContention(new ContentionId("UC-L2"), 1, ContentionKind.CLAIM, Optional.empty(), s("A."),
        List.of(new NonfrivolousArgument(ArgumentMode.EXTEND, s("an argument"), List.of(PersistenceFixtures.CASE, PersistenceFixtures.CASE))));
    assertUnstorable(withBody("UC", bodyWith(List.of(anchored), List.of(), List.of())), "twice");
  }

  @Test
  void theSameEvidenceTwiceInOneContentionIsRefused() throws SQLException {
    FactualContention twice = new FactualContention(new FactId("UD-F1"), 1, s("A."),
        new Evidenced(List.of(EvidenceLinks.of(PersistenceFixtures.PAGE), new EvidenceLink(PersistenceFixtures.PAGE, Optional.of(s("by another query"))))));
    assertUnstorable(withBody("UD", bodyWith(List.of(), List.of(twice), List.of())), "twice");
  }

  @Test
  void theSameLinkTwiceIsRefused() throws SQLException {
    UnsignedPaper<Frcp11> paper = PersistenceFixtures.unsigned("UE");
    SupportsLink link = paper.body().links().get(0);
    Body body = paper.body();
    Body twice = new Body(body.purpose(), body.legal(), body.facts(), body.denials(), List.of(link, new SupportsLink(link.legal(), link.fact(), LinkBasis.PROPOSED)), body.verification());
    assertUnstorable(UnsignedPaper.draft(new Frcp11(), paper.header(), twice), "twice");
  }

  @Test
  void whateverTheSignerWritesIsStoredAndNoTextIsASentinelForADetailThatIsAbsent() throws SQLException {
    // no text stands for "not stated": the words that the store once used for it are an ordinary statement, and a detail that is absent is NULL
    var words = new io.github.metavacua.rule11.domain.factual.Anticipated(Optional.of(s("a thing")), Optional.of(s("not stated in the source")), Optional.of(s("not stated in the source")), Optional.empty());
    var absent = new io.github.metavacua.rule11.domain.factual.Anticipated(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    FactualContention first = new FactualContention(new FactId("UF-F1"), 1, s("A."), words);
    FactualContention second = new FactualContention(new FactId("UF-F2"), 2, s("B."), absent);
    UnsignedPaper<Frcp11> paper = withBody("UF", bodyWith(List.of(), List.of(first, second), List.of()));
    TestStore store = TestStore.in(dir);
    store.repository().save(paper);
    assertEquals(paper, store.repository().find(paper.id()).orElseThrow());
    assertEquals(List.of(List.of("a thing", "not stated in the source", "not stated in the source"), List.of("NULL", "NULL", "NULL")),
        store.rows("SELECT coalesce(what, 'NULL'), coalesce(why_likely, 'NULL'), coalesce(plan, 'NULL') FROM identification ORDER BY rowid"));
  }

  @Test
  void everyColumnThatMayBeAbsentIsNullWhenItIsAbsentAndNeverTheEmptyString() throws SQLException {
    TestStore store = TestStore.in(dir);
    store.repository().save(Fixtures.smallest());
    store.repository().save(PersistenceFixtures.unsigned("EA"));
    assertEquals(List.of("NULL"), store.rows("SELECT coalesce(denials_statement, 'NULL') FROM paper WHERE id = 'FX0'").stream().map(r -> r.get(0)).toList());
    for (String column : List.of("paper.denials_statement", "evidence.locator", "legal_contention.heading", "fact_evidence.derivation", "denial_evidence.derivation",
        "identification.what", "identification.why_likely", "identification.plan", "identification.source_ref", "identification.source_href")) {
      String[] at = column.split("\\.");
      assertEquals(0, store.count("SELECT count(*) FROM " + at[0] + " WHERE " + at[1] + " = ''"), at[0] + " holds the empty string for " + at[1]);
    }
    assertEquals(1, store.count("SELECT count(*) FROM identification WHERE what IS NULL AND source_ref IS NULL AND source_href IS NULL AND why_likely IS NULL AND plan IS NULL"),
        "the one identification that states nothing beyond the contention's own sentence, and has no source");
  }

  @Test
  void aDateOutsideTheYears0000To9999IsRefused() throws SQLException {
    UnsignedPaper<Frcp11> small = Fixtures.smallest();
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), new Header(new PaperId("UH"), small.header().category(),
        small.header().title(), small.header().court(), small.header().matter(), small.header().proponent(), LocalDate.of(10000, 1, 1)), small.body());
    assertUnstorable(paper, "10000");
  }

  // ------------------------------------------------------------------------------------------------ (b) the topics of factual contentions

  @Test
  void theSignersAccountOfTheInquiryIsStoredAsWrittenAndFoundAgainAndNoAccountIsNull() throws SQLException {
    TestStore store = TestStore.in(dir);
    UnsignedPaper<Frcp11> with = PersistenceFixtures.unsigned("IA");
    SignedPaper<Frcp11> without = PersistenceFixtures.signed("IB");
    store.repository().save(with);
    store.repository().save(without);
    assertEquals(Optional.of(PersistenceFixtures.INQUIRY), store.repository().find(with.id()).orElseThrow().body().inquiry());
    assertEquals(Optional.empty(), store.repository().find(without.id()).orElseThrow().body().inquiry());
    assertEquals(List.of(List.of("IA", PersistenceFixtures.INQUIRY.text()), List.of("IB", "NULL")), store.rows("SELECT id, coalesce(inquiry_text, 'NULL') FROM paper ORDER BY id"));
  }

  @Test
  void aPaperIsFoundAgainWithTheTopicsOfItsFactualContentions() throws SQLException {
    TestStore store = TestStore.in(dir);
    UnsignedPaper<Frcp11> paper = PersistenceFixtures.unsigned("TA");
    store.repository().save(paper);
    Paper<? extends Regime> found = store.repository().find(paper.id()).orElseThrow();
    assertEquals(paper, found);
    assertEquals(Set.of("restraint"), found.body().facts().get(0).topics());
    assertEquals(Set.of("disclosure", "evidence"), found.body().facts().get(1).topics());
    assertEquals(Set.of(), found.body().facts().get(2).topics());
    assertEquals(List.of(List.of("TA-F1", "restraint"), List.of("TA-F2", "disclosure"), List.of("TA-F2", "evidence")),
        store.rows("SELECT fact_id, topic FROM fact_topic ORDER BY rowid"), "the topics are written in a fixed order, and a contention that has none has no row");
  }

  @Test
  void aPaperIsFoundAgainWithTheReferencesBetweenItsContentionsOfEveryKindAndTheyAreWrittenInAFixedOrder() throws SQLException {
    TestStore store = TestStore.in(dir);
    UnsignedPaper<Frcp11> paper = PersistenceFixtures.rich();
    store.repository().save(paper);
    Paper<? extends Regime> found = store.repository().find(paper.id()).orElseThrow();
    assertEquals(paper, found);
    assertEquals(4, found.body().references().size());
    assertEquals(List.of(List.of("RICH", "RICH-F2", "RICH-F1"), List.of("RICH", "RICH-F3", "RICH-L2"), List.of("RICH", "RICH-L1", "RICH-F3"), List.of("RICH", "RICH-L2", "RICH-L1")),
        store.rows("SELECT paper_id, from_id, to_id FROM contention_reference ORDER BY rowid"), "written in the order of the ids that they join, whatever order the set has");
    assertEquals(List.of(), store.violatingViews());
  }

  @Test
  void aPaperWhoseContentionsNameNoneHasNoReferenceRowAndNoneInTheModel() throws SQLException {
    TestStore store = TestStore.in(dir);
    UnsignedPaper<Frcp11> paper = PersistenceFixtures.smallest("RN");
    store.repository().save(paper);
    assertEquals(0, store.count("SELECT count(*) FROM contention_reference"));
    assertEquals(java.util.Set.of(), store.repository().find(paper.id()).orElseThrow().body().references());
  }

  private static UnsignedPaper<? extends Regime> unsigned(Paper<? extends Regime> paper) {
    if (paper instanceof UnsignedPaper<? extends Regime> unsigned) return unsigned;
    throw new AssertionError("the paper " + paper.id() + " is not unsigned");
  }

  @Test
  void aSelectionMadeFromThePaperThatWasFoundIsTheSelectionMadeFromTheOriginal() {
    // a paper copied through the port keeps its topics, so a selection (an essay on demand) still selects: the topics were once a column that the model did not have,
    // and a copy of a paper selected nothing, in silence
    UnsignedPaper<Frcp11> original = PersistenceFixtures.unsigned("TB");
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    repository.save(original);
    UnsignedPaper<? extends Regime> found = unsigned(repository.find(original.id()).orElseThrow());

    Set<String> topics = Set.of("restraint", "disclosure");
    Set<FactId> fromOriginal = original.body().factsOnTopics(topics);
    assertEquals(Set.of(new FactId("TB-F1"), new FactId("TB-F2")), fromOriginal);
    assertEquals(fromOriginal, found.body().factsOnTopics(topics));
    assertEquals(Set.of(new FactId("TB-F2")), found.body().factsOnTopics(Set.of("evidence", "nothing")));
    assertEquals(Set.of(), found.body().factsOnTopics(Set.of("nothing")));

    PaperId essay = new PaperId("TB-essay");
    assertEquals(original.restrictedTo(essay, s("An essay"), fromOriginal), found.restrictedTo(essay, s("An essay"), found.body().factsOnTopics(topics)));
  }

  @Test
  void aTopicWithQuotesAndSqlInItIsKeptAsItIs() throws SQLException {
    FactualContention fact = new FactualContention(new FactId("TD-F1"), 1, s("A."), new Evidenced(List.of(EvidenceLinks.of(PersistenceFixtures.PAGE))),
        Set.of("it's", "x') OR ('1' = '1", "\u65E5\u672C\u8A9E; DROP TABLE paper; --"));
    UnsignedPaper<Frcp11> paper = withBody("TD", bodyWith(List.of(), List.of(fact), List.of()));
    TestStore store = TestStore.in(dir);
    store.repository().save(paper);
    assertEquals(paper, store.repository().find(paper.id()).orElseThrow());
    assertEquals(3, store.count("SELECT count(*) FROM fact_topic"));
    assertEquals(1, store.count("SELECT count(*) FROM paper"));
  }

  // ------------------------------------------------------------------------------------------------ text is kept as it is

  @Test
  void textWithQuotesLineBreaksAndCharactersOfEveryScriptIsKeptAsItIs() {
    String awkward = "It's a \"claim\"; DROP TABLE paper; -- \\ % _ \n second line\r\n\ttabbed, éü 日本語 مرحبا 😀 end ";
    UnsignedPaper<Frcp11> small = Fixtures.smallest();
    LegalContention contention = new LegalContention(new ContentionId("AW-L1"), 1, ContentionKind.CLAIM, Optional.of(s(awkward)), s(awkward),
        List.of(new NonfrivolousArgument(ArgumentMode.EXTEND, s(awkward), List.of())));
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), small.header().retitled(new PaperId("AW"), s(awkward)),
        new Body(small.body().purpose(), List.of(contention), List.of(), new Denials.NoneStated(s(awkward)), List.of(), small.body().verification()));
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    repository.save(paper);
    assertEquals(paper, repository.find(paper.id()).orElseThrow());
  }

  @Test
  void anAuthorityWithAnEmptyUrlIsRefusedByTheModelAndByTheStoreAndNoUrlIsNull() throws SQLException {
    assertThrows(IllegalArgumentException.class, () -> new Authority(new AuthorityId("AU-EMPTY"), AuthorityKind.RULE, "A rule with an empty url", Optional.of(URI.create(""))));
    TestStore store = TestStore.in(dir);
    for (String blank : List.of("''", "'  '")) {
      SQLException refused = assertThrows(SQLException.class, () -> store.execute("INSERT INTO authority (id, kind, citation, url) VALUES ('AU-BLANK', 'RULE', 'A rule', " + blank + ")"));
      assertTrue(refused.getMessage().contains("CHECK constraint failed: url IS NULL OR length(trim(url)) > 0"), refused.getMessage());
    }
    Authority none = new Authority(new AuthorityId("AU-NONE"), AuthorityKind.RULE, "A rule with no url", Optional.empty());
    LegalContention contention = new LegalContention(new ContentionId("AE-L1"), 1, ContentionKind.CLAIM, Optional.empty(), s("A claim."), List.of(new ExistingLaw(List.of(none))));
    UnsignedPaper<Frcp11> small = Fixtures.smallest();
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), small.header().retitled(new PaperId("AE"), s("A paper")),
        new Body(small.body().purpose(), List.of(contention), List.of(), new Denials.None(), List.of(), small.body().verification()));
    store.repository().save(paper);
    assertEquals(paper, store.repository().find(paper.id()).orElseThrow());
    assertEquals(List.of("NULL"), store.rows("SELECT coalesce(url, 'NULL') FROM authority ORDER BY id").stream().map(r -> r.get(0)).toList());
  }

  @Test
  void aLinkThatTheStoreHoldsAndIsNotAUriIsACorruptStoreThatNamesTheLink() throws SQLException {
    TestStore store = TestStore.in(dir);
    store.repository().save(Fixtures.everyKind());
    store.execute("UPDATE evidence SET source = 'a link with a space' WHERE id = 'EV-FX1'");
    CorruptStoreException e = assertThrows(CorruptStoreException.class, () -> store.repository().find(new PaperId("FX1")));
    assertTrue(e.getMessage().contains("evidence.source is 'a link with a space', which is not a URI"), e.getMessage());
    store.execute("UPDATE evidence SET source = 'https://example.invalid/page' WHERE id = 'EV-FX1'");
    store.execute("UPDATE identification SET source_href = 'evidence/a b.md' WHERE fact_id = 'FX-F2'");
    CorruptStoreException href = assertThrows(CorruptStoreException.class, () -> store.repository().find(new PaperId("FX1")));
    assertTrue(href.getMessage().contains("identification.source_href is 'evidence/a b.md', which is not a URI"), href.getMessage());
    store.execute("UPDATE identification SET source_href = 'evidence/fixture.md' WHERE fact_id = 'FX-F2'");
    store.execute("UPDATE authority SET url = 'https://example.invalid/<case>' WHERE id = 'AU-FX2'");
    CorruptStoreException url = assertThrows(CorruptStoreException.class, () -> store.repository().find(new PaperId("FX1")));
    assertTrue(url.getMessage().contains("authority.url is 'https://example.invalid/<case>', which is not a URI"), url.getMessage());
  }

  @Test
  void datesAtTheEdgesOfTheRangeThatTheStoreHoldsAreKept() {
    UnsignedPaper<Frcp11> small = Fixtures.smallest();
    EvidenceItem oldest = new EvidenceItem(new EvidenceId("EV-DA"), EvidenceKind.WEB_PAGE, s("an item"), URI.create("https://example.invalid/da"), Optional.empty(),
        Optional.of(LocalDate.of(0, 1, 1)), Optional.empty(), false);
    FactualContention fact = new FactualContention(new FactId("DA-F1"), 1, s("A."), new Evidenced(List.of(EvidenceLinks.of(oldest))));
    Header header = new Header(new PaperId("DA"), small.header().category(), small.header().title(), small.header().court(), small.header().matter(),
        small.header().proponent(), LocalDate.of(9999, 12, 31));
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), header,
        new Body(small.body().purpose(), List.of(), List.of(fact), new Denials.None(), List.of(), small.body().verification()));
    SqlitePaperRepository repository = TestStore.in(dir).repository();
    repository.save(paper);
    assertEquals(paper, repository.find(paper.id()).orElseThrow());
  }

  @Test
  void loadsAreDeterministic() {
    // the same database gives equal papers every time, in the order the lists were saved in
    TestStore store = TestStore.in(dir);
    store.repository().save(PersistenceFixtures.rich());
    Paper<? extends Regime> first = store.repository().find(new PaperId("RICH")).orElseThrow();
    for (int i = 0; i < 5; i++) assertEquals(first, store.repository().find(new PaperId("RICH")).orElseThrow());
    assertEquals(PersistenceFixtures.rich(), first);
  }

  @Test
  void nothingIsStoredByAPaperThatTheStoreCannotHold() throws SQLException {
    // the same refusal when the paper has already been written part of the way: the writer refuses before the database is touched
    TestStore store = TestStore.in(dir);
    FactualContention twice = new FactualContention(new FactId("UI-F1"), 1, s("A."),
        new Evidenced(List.of(EvidenceLinks.of(PersistenceFixtures.PAGE), EvidenceLinks.of(PersistenceFixtures.PAGE))));
    assertThrows(UnstorablePaperException.class, () -> store.repository().save(withBody("UI", bodyWith(List.of(), List.of(twice), List.of()))));
    assertEquals(0, rowsInAllTables(store));
  }
}
