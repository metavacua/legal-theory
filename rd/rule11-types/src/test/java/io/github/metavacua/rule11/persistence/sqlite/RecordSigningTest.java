package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;
import io.github.metavacua.rule11.shared.Sha256;

/**
 * Recording a signing: the step from an unsigned paper to a signed one, which the model makes as a value ({@code UnsignedPaper.sign}) and the store records
 * in one transaction. The base database has {@code U1}, an unsigned pleading that is verified and has every kind of support and denial, {@code S1}, a signed one,
 * and {@code N1}, the smallest paper. What a signer writes is a signature that a person supplied: the store records it, and makes none.
 */
class RecordSigningTest {

  @TempDir
  static Path shared;
  private static BaseStore base;

  @BeforeAll
  static void makeBase() {
    base = new BaseStore(shared);
  }

  private static final Signature SIGNATURE = new Signature(List.of(
      new AttorneyOfRecord("A. Signer (a placeholder)", new ContactDetails("1 Signing Way (not an address)", "signer@example.invalid", "+0 000 000 0003")),
      new UnrepresentedParty("B. Signer (a placeholder)", new ContactDetails("2 Signing Way (not an address)", "party@example.invalid", "+0 000 000 0004"))),
      LocalDate.of(2000, 1, 5), Sha256.of("what was signed"));

  private static final UnsignedPaper<Frcp11> U = PersistenceFixtures.unsigned("U1");
  private static final UnsignedPaper<Frcp11> N = PersistenceFixtures.smallest("N1");
  private static final SignedPaper<Frcp11> S = PersistenceFixtures.signed("S1");

  private static TestStore fresh() {
    return base.copyIn(shared);
  }

  /** Every row of every table of the schema, by table, each table in the order of its rows: the whole content of the database. */
  private static Map<String, List<List<String>>> snapshot(TestStore store, String... except) throws SQLException {
    List<String> skipped = List.of(except);
    Map<String, List<List<String>>> tables = new LinkedHashMap<>();
    for (String table : store.strings("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite\\_%' ESCAPE '\\' ORDER BY name"))
      if (!skipped.contains(table)) tables.put(table, store.rows("SELECT * FROM " + table + " ORDER BY rowid"));
    return tables;
  }

  private static final String PAPER_WITHOUT_STATE = "SELECT id, regime_id, category, title, court, matter, proponent, doc_date, purpose_text, inquiry_text, denials_statement, "
      + "verification FROM paper ORDER BY id";

  // ------------------------------------------------------------------------------------------------ what it does

  @Test
  void aStoredUnsignedPaperIsStoredSignedAndIsTheSignedPaperThatTheModelMakes() {
    TestStore store = fresh();
    store.repository().recordSigning(new PaperId("N1"), SIGNATURE);
    Paper<? extends Regime> found = store.repository().find(new PaperId("N1")).orElseThrow();
    assertInstanceOf(SignedPaper.class, found);
    assertEquals(N.sign(SIGNATURE), found);
    assertEquals(SIGNATURE, ((SignedPaper<?>) found).signature());

    store.repository().recordSigning(new PaperId("U1"), SIGNATURE);
    assertEquals(U.sign(SIGNATURE), store.repository().find(new PaperId("U1")).orElseThrow(), "a paper that is verified, and has contentions and denials, as well");
  }

  @Test
  void theDatabaseReportsNothingAfterwardsWhereTheHalvesOfASigningAreReported() throws SQLException {
    TestStore whole = fresh();
    whole.repository().recordSigning(new PaperId("N1"), SIGNATURE);
    assertEquals(List.of(), whole.violatingViews());
    assertEquals(0, whole.count("SELECT count(*) FROM v_violation"));

    // the state without the signature, and the signature without the state, are what the views of the schema report
    TestStore state = fresh();
    state.execute("UPDATE paper SET state = 'SIGNED' WHERE id = 'N1'");
    assertEquals(List.of("v_signed_without_signature"), state.violatingViews());
    TestStore signature = fresh();
    signature.execute("INSERT INTO signature (paper_id, signed_on, content_sha256) VALUES ('N1', '2000-01-05', '" + SIGNATURE.contentDigest().hex() + "')");
    assertEquals(List.of("v_unsigned_with_signature"), signature.violatingViews());
  }

  @Test
  void theStateTheSignersAndTheSignatureChangeAndNothingElseDoes() throws SQLException {
    TestStore store = fresh();
    Map<String, List<List<String>>> before = snapshot(store, "paper", "signer", "signature");
    List<List<String>> paperBefore = store.rows(PAPER_WITHOUT_STATE);
    List<List<String>> statesBefore = store.rows("SELECT id, state FROM paper ORDER BY id");
    int signersBefore = store.count("SELECT count(*) FROM signer");
    int signaturesBefore = store.count("SELECT count(*) FROM signature");

    store.repository().recordSigning(new PaperId("N1"), SIGNATURE);

    assertEquals(before, snapshot(store, "paper", "signer", "signature"), "no other table is touched");
    assertEquals(paperBefore, store.rows(PAPER_WITHOUT_STATE), "no other column of any paper is touched");
    List<List<String>> statesAfter = new ArrayList<>(statesBefore);
    statesAfter.set(statesAfter.indexOf(List.of("N1", "UNSIGNED")), List.of("N1", "SIGNED"));
    assertEquals(statesAfter, store.rows("SELECT id, state FROM paper ORDER BY id"), "the state of that paper, and of no other, is what changed");
    assertEquals(signersBefore + 2, store.count("SELECT count(*) FROM signer"));
    assertEquals(signaturesBefore + 1, store.count("SELECT count(*) FROM signature"));
    assertEquals(List.of(List.of("ATTORNEY_OF_RECORD", "A. Signer (a placeholder)"), List.of("UNREPRESENTED_PARTY", "B. Signer (a placeholder)")),
        store.rows("SELECT kind, name FROM signer WHERE paper_id = 'N1' ORDER BY id"), "the signers are in the order of the signature");
    assertEquals(List.of(List.of("N1", "2000-01-05", SIGNATURE.contentDigest().hex())), store.rows("SELECT paper_id, signed_on, content_sha256 FROM signature WHERE paper_id = 'N1'"));
    assertEquals(S, store.repository().find(new PaperId("S1")).orElseThrow(), "the signed paper that was stored is as it was");
  }

  // ------------------------------------------------------------------------------------------------ what it refuses, and changes nothing

  @Test
  void aPaperThatIsNotStoredCannotBeSigned() throws SQLException {
    TestStore store = fresh();
    Map<String, List<List<String>>> before = snapshot(store);
    PaperNotStoredException refused = assertThrows(PaperNotStoredException.class, () -> store.repository().recordSigning(new PaperId("NOPE"), SIGNATURE));
    assertInstanceOf(NoSuchElementException.class, refused);
    assertTrue(refused.getMessage().contains("NOPE"), refused.getMessage());
    assertEquals(before, snapshot(store), "nothing was written");
  }

  @Test
  void aPaperThatIsSignedAlreadyIsNotSignedAgain() throws SQLException {
    TestStore store = fresh();
    Map<String, List<List<String>>> before = snapshot(store);
    AlreadySignedException refused = assertThrows(AlreadySignedException.class, () -> store.repository().recordSigning(new PaperId("S1"), SIGNATURE));
    assertInstanceOf(IllegalStateException.class, refused);
    assertTrue(refused.getMessage().contains("S1"), refused.getMessage());
    assertEquals(before, snapshot(store), "nothing was written");
    assertEquals(S, store.repository().find(new PaperId("S1")).orElseThrow(), "the signature that was recorded is the one that stays");
  }

  @Test
  void aSigningIsRecordedOnceAndTheSecondTimeIsRefused() throws SQLException {
    TestStore store = fresh();
    store.repository().recordSigning(new PaperId("N1"), SIGNATURE);
    Map<String, List<List<String>>> after = snapshot(store);
    assertThrows(AlreadySignedException.class, () -> store.repository().recordSigning(new PaperId("N1"), SIGNATURE));
    assertEquals(after, snapshot(store));
  }

  @Test
  void aSigningThatFailsHalfWayLeavesThePaperUnsignedAndEverythingAsItWas() throws SQLException {
    for (String table : List.of("signature", "signer")) {
      TestStore store = fresh();
      store.execute("CREATE TRIGGER refuse_" + table + " BEFORE INSERT ON " + table + " BEGIN SELECT RAISE(ABORT, 'refused for the test'); END");
      Map<String, List<List<String>>> before = snapshot(store);
      UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> store.repository().recordSigning(new PaperId("N1"), SIGNATURE));
      assertTrue(refused.getMessage().contains("refused for the test"), refused.getMessage());
      assertEquals(before, snapshot(store), "the state was changed first, and was rolled back with the rest (" + table + ")");
      assertEquals(N, store.repository().find(new PaperId("N1")).orElseThrow());
    }
  }

  @Test
  void aSignatureThatTheStoreCannotHoldIsRefusedAndNothingIsWritten() throws SQLException {
    TestStore store = fresh();
    Map<String, List<List<String>>> before = snapshot(store);
    Signature late = new Signature(SIGNATURE.signers(), LocalDate.of(10000, 1, 1), SIGNATURE.contentDigest());
    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> store.repository().recordSigning(new PaperId("N1"), late));
    assertTrue(refused.getMessage().contains("10000"), refused.getMessage());
    assertEquals(before, snapshot(store));
  }

  @Test
  void aNullIdOrSignatureIsRefused() {
    TestStore store = fresh();
    assertThrows(NullPointerException.class, () -> store.repository().recordSigning(null, SIGNATURE));
    assertThrows(NullPointerException.class, () -> store.repository().recordSigning(new PaperId("N1"), null));
  }
}
