package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.EvidenceId;
import io.github.metavacua.rule11.domain.factual.EvidenceItem;
import io.github.metavacua.rule11.domain.factual.EvidenceKind;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.LinkBasis;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.SupportsLink;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.persistence.row.CorruptStoreException;
import io.github.metavacua.rule11.persistence.row.UnstorablePaperException;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.EvidenceLinks;

/**
 * The rules on which the database and the model do not say the same, each pinned from all three sides, so that a gap can neither widen nor close unnoticed.
 *
 * <p>The store is stricter than the model where it keys a row by what the row is about: the model lets a contention cite one item of evidence twice, or a
 * warrant one authority, or two papers give one id to two different items; the store has one row for each, and the adapter refuses such a paper with an
 * {@link UnstorablePaperException} instead of changing it. The schema is looser than the model where a CHECK constraint cannot say what the model says:
 * white space other than the space, and a link that is not a URI (text with a space in it: {@code SqlitePaperRepositoryTest} tests that); there the loader refuses the rows with a {@link CorruptStoreException}. (A character that XML 1.0 forbids is not one of
 * these any more: the model keeps any text, and the XML renderers refuse it when they write.) {@code Body} would be the place to forbid the first kind, and
 * then these cases would be defects of both.
 */
class KnownDivergencesTest {

  @TempDir
  static Path shared;
  private static BaseStore base;

  @BeforeAll
  static void makeBase() {
    base = new BaseStore(shared);
  }

  private static Statement s(String text) {
    return Statement.of(text);
  }

  private static UnsignedPaper<Frcp11> paperWith(String id, Body body) {
    return UnsignedPaper.draft(new Frcp11(), PersistenceFixtures.smallest(id).header(), body);
  }

  private static Body bodyWith(List<LegalContention> legal, List<FactualContention> facts, List<SupportsLink> links) {
    return new Body(PersistenceFixtures.smallest("X").body().purpose(), legal, facts, new Denials.None(), links, PersistenceFixtures.smallest("X").body().verification());
  }

  // ------------------------------------------------------------------------------------------------ the store is stricter than the model

  @Test
  void aContentionThatCitesOneItemOfEvidenceTwice() throws SQLException {
    TestStore store = base.copyIn(shared);
    SQLException refused = assertThrows(SQLException.class,
        () -> store.execute("INSERT INTO fact_evidence (fact_id, evidence_id, derivation) VALUES ('U1-F1', 'EV-PF1', 'by another query')"));
    assertTrue(refused.getMessage().contains("UNIQUE constraint failed: fact_evidence.fact_id, fact_evidence.evidence_id"), refused.getMessage());

    EvidenceLink first = EvidenceLinks.of(PersistenceFixtures.PAGE);
    EvidenceLink again = new EvidenceLink(PersistenceFixtures.PAGE, Optional.of(s("by another query")));
    FactualContention fact = new FactualContention(new FactId("X-F1"), 1, s("A fact."), new Evidenced(List.of(first, again)));
    UnsignedPaper<Frcp11> paper = paperWith("DA", bodyWith(List.of(), List.of(fact), List.of()));   // the model builds it
    assertThrows(UnstorablePaperException.class, () -> store.repository().save(paper));            // the store refuses it, and says so
  }

  @Test
  void aWarrantThatCitesOneAuthorityTwice() throws SQLException {
    TestStore store = base.copyIn(shared);
    SQLException refused = assertThrows(SQLException.class, () -> store.execute("INSERT INTO warrant_authority (warrant_id, authority_id) "
        + "VALUES ((SELECT id FROM warrant WHERE legal_contention_id = 'U1-L1' AND kind = 'EXISTING_LAW'), 'AU-PF1')"));
    assertTrue(refused.getMessage().contains("UNIQUE constraint failed: warrant_authority.warrant_id, warrant_authority.authority_id"), refused.getMessage());

    LegalContention twice = new LegalContention(new ContentionId("X-L1"), 1, ContentionKind.CLAIM, Optional.empty(), s("A claim."),
        List.of(new ExistingLaw(List.of(PersistenceFixtures.STATUTE, PersistenceFixtures.STATUTE))));
    UnsignedPaper<Frcp11> paper = paperWith("DB", bodyWith(List.of(twice), List.of(), List.of()));
    assertThrows(UnstorablePaperException.class, () -> store.repository().save(paper));
  }

  @Test
  void twoLinksBetweenTheSameTwoContentions() throws SQLException {
    TestStore store = base.copyIn(shared);
    SQLException refused = assertThrows(SQLException.class,
        () -> store.execute("INSERT INTO supports_edge (legal_id, fact_id, basis) VALUES ('U1-L1', 'U1-F1', 'PROPOSED')"));
    assertTrue(refused.getMessage().contains("UNIQUE constraint failed: supports_edge.legal_id, supports_edge.fact_id"), refused.getMessage());

    UnsignedPaper<Frcp11> u = PersistenceFixtures.unsigned("DC");
    SupportsLink link = u.body().links().get(0);
    Body b = u.body();
    Body twice = new Body(b.purpose(), b.legal(), b.facts(), b.denials(), List.of(link, new SupportsLink(link.legal(), link.fact(), LinkBasis.PROPOSED)), b.verification());
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), u.header(), twice);   // the model builds it
    assertThrows(UnstorablePaperException.class, () -> store.repository().save(paper));
  }

  @Test
  void twoDifferentItemsOfEvidenceThatShareAnId() throws SQLException {
    TestStore store = base.copyIn(shared);
    SQLException refused = assertThrows(SQLException.class, () -> store.execute(Templates.of("evidence").insert(java.util.Map.of("id", "'EV-PF1'"))));
    assertTrue(refused.getMessage().contains("UNIQUE constraint failed: evidence.id"), refused.getMessage());

    EvidenceItem other = new EvidenceItem(new EvidenceId("EV-PF1"), EvidenceKind.WEB_PAGE, s("another item"), URI.create("https://example.invalid/another"), Optional.empty(), Optional.empty(), Optional.empty(), false);
    FactualContention a = new FactualContention(new FactId("X-F1"), 1, s("A."), new Evidenced(List.of(EvidenceLinks.of(PersistenceFixtures.PAGE))));
    FactualContention b = new FactualContention(new FactId("X-F2"), 2, s("B."), new Evidenced(List.of(EvidenceLinks.of(other))));
    UnsignedPaper<Frcp11> paper = paperWith("DD", bodyWith(List.of(), List.of(a, b), List.of()));   // the model has no catalogue of items: it builds
    assertThrows(UnstorablePaperException.class, () -> store.repository().save(paper));
  }

  @Test
  void aPaperMadeFromTheRecordOfAnotherKeepsTheIdsOfItsContentions() throws SQLException {
    TestStore store = base.copyIn(shared);
    UnsignedPaper<Frcp11> u = PersistenceFixtures.unsigned("U1");
    UnsignedPaper<Frcp11> essay = u.restrictedTo(new PaperId("DE"), s("An essay"), Set.of(new FactId("U1-F1")));   // the model: the same contentions, a new paper
    assertEquals(Set.of(new FactId("U1-F1")), Set.copyOf(essay.body().facts().stream().map(FactualContention::id).toList()));
    UnstorablePaperException refused = assertThrows(UnstorablePaperException.class, () -> store.repository().save(essay));
    assertTrue(refused.getMessage().contains("UNIQUE constraint failed"), refused.getMessage());
  }

  // ------------------------------------------------------------------------------------------------ the schema is looser than the model

  /** Not a divergence now: text is text, so the database, the model and the loader keep a character that XML 1.0 forbids, and the XML renderers refuse it when they write. */
  @Test
  void aCharacterThatXmlCannotCarryIsInTheDatabaseAndInTheModelAndTheLoaderKeepsIt() throws SQLException {
    TestStore store = base.copyIn(shared);
    assertDoesNotThrow(() -> store.execute("UPDATE legal_contention SET text = 'a claim' || char(1) WHERE id = 'U1-L1'"));
    assertEquals(List.of(), store.violatingViews());

    assertEquals("a claim\u0001", s("a claim\u0001").text());   // the model keeps it
    assertEquals("a claim\u0001", store.repository().find(new PaperId("U1")).orElseThrow().body().legal().get(0).text().text());
    assertEquals(PersistenceFixtures.signed("S1"), store.repository().find(new PaperId("S1")).orElseThrow(), "the other papers load as they did");
  }

  @Test
  void whiteSpaceThatIsNotTheSpaceIsNotBlankToTheDatabaseAndIsBlankToTheLoader() throws SQLException {
    TestStore store = base.copyIn(shared);
    assertDoesNotThrow(() -> store.execute("UPDATE legal_contention SET text = char(9, 10) WHERE id = 'U1-L1'"));   // SQLite's trim() trims spaces only
    assertEquals(List.of(), store.violatingViews());

    assertThrows(IllegalArgumentException.class, () -> s("\t\n"));
    CorruptStoreException refused = assertThrows(CorruptStoreException.class, () -> store.repository().find(new PaperId("U1")));
    assertTrue(refused.getMessage().contains("legal_contention.text"), refused.getMessage());
  }
}
