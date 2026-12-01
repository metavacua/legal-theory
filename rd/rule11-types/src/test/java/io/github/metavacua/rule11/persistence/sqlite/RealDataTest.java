package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.persistence.row.PaperToRows;
import io.github.metavacua.rule11.persistence.row.RegimeRows;

/**
 * The repository's own certification, as {@code tools/lift.py} loads it into the schema: paper P1. The file {@code data.sqlite} is made by running that tool and
 * is not in the repository, so the test is skipped when the file is not there (and when it was made by an earlier schema). The file is copied first; it is
 * never opened for writing.
 */
class RealDataTest {

  private static final Path DATA = Path.of("data.sqlite");

  @TempDir
  Path dir;

  private TestStore copyOfTheLiftedData() throws IOException, SQLException {
    assumeTrue(Files.exists(DATA), "data.sqlite is made by tools/lift.py (run.sh step 5); run it to run this test");
    Path copy = dir.resolve("lifted.sqlite");
    Files.copy(DATA, copy);
    TestStore store = TestStore.at(copy);
    // what lift.py made is a database of the schema that is on the class path now, or this test has nothing to say about it
    String objects = "SELECT type, name, sql FROM sqlite_master ORDER BY type, name";
    assumeTrue(store.rows(objects).equals(TestStore.in(dir).rows(objects)),
        "data.sqlite was made by another schema than sql/schema.sql; run tools/lift.py again (run.sh does, in step 3) to run this test");
    return store;
  }

  @Test
  void thePaperP1LoadsAsAnUnsignedPaperUnderRule11WithItsContentionsAndLinks() throws IOException, SQLException {
    TestStore store = copyOfTheLiftedData();
    Paper<? extends Regime> paper = store.repository().find(new PaperId("P1")).orElseThrow();

    assertInstanceOf(UnsignedPaper.class, paper);
    assertEquals(new Frcp11(), paper.regime());
    assertEquals(6, paper.body().legal().size());
    assertEquals(11, paper.body().facts().size());
    assertEquals(14, paper.body().links().size());
    assertEquals(Optional.empty(), paper.header().court(), "the original names no court, so the paper has none: no text stands for it");
    assertEquals(List.of(List.of("NULL")), store.rows("SELECT coalesce(court, 'NULL') FROM paper WHERE id = 'P1'"));
  }

  @Test
  void everyContentionTextIsTheTextThatTheDatabaseHolds() throws IOException, SQLException {
    TestStore store = copyOfTheLiftedData();
    Paper<? extends Regime> paper = store.repository().find(new PaperId("P1")).orElseThrow();

    List<List<String>> legal = store.rows("SELECT id, text, heading FROM legal_contention WHERE paper_id = 'P1' ORDER BY seq");
    assertEquals(legal.size(), paper.body().legal().size());
    for (int i = 0; i < legal.size(); i++) {
      LegalContention contention = paper.body().legal().get(i);
      assertEquals(legal.get(i).get(0), contention.id().value());
      assertEquals(legal.get(i).get(1), contention.text().text(), "the text of " + contention.id());
      assertEquals(legal.get(i).get(2), contention.heading().orElseThrow().text(), "the heading of " + contention.id());
    }
    List<List<String>> facts = store.rows("SELECT id, text FROM factual_contention WHERE paper_id = 'P1' ORDER BY seq");
    assertEquals(facts.size(), paper.body().facts().size());
    for (int i = 0; i < facts.size(); i++) {
      FactualContention contention = paper.body().facts().get(i);
      assertEquals(facts.get(i).get(0), contention.id().value());
      assertEquals(facts.get(i).get(1), contention.text().text(), "the text of " + contention.id());
    }
  }

  @Test
  void theDatabaseHoldsNoViolationAndTheModelHoldsWhatTheDatabaseHolds() throws IOException, SQLException {
    TestStore store = copyOfTheLiftedData();
    assertEquals(0, store.count("SELECT count(*) FROM v_violation"));
    Paper<? extends Regime> paper = store.repository().find(new PaperId("P1")).orElseThrow();

    // the eight contentions that cite evidence are evidenced, and the three that are only identified are anticipated, as the rows say
    long evidenced = paper.body().facts().stream().filter(f -> f.support() instanceof Evidenced).count();
    long anticipated = paper.body().facts().stream().filter(f -> f.support() instanceof Anticipated).count();
    assertEquals(store.count("SELECT count(DISTINCT fact_id) FROM fact_evidence"), evidenced);
    assertEquals(8, evidenced);
    assertEquals(3, anticipated);
    assertEquals(11, store.count("SELECT count(*) FROM evidence"));

    // the paper states that it denies none; each of the three contentions that are only identified is its own identification, as its own sentence says what is identified,
    // so the store holds one row for it, which has the place where the author says the identification is made and says nothing that the author did not write
    assertInstanceOf(Denials.NoneStated.class, paper.body().denials());
    assertEquals(3, store.count("SELECT count(*) FROM identification"));
    assertEquals(List.of("the evidence to be gathered"), List.of(((Anticipated) paper.body().facts().get(8).support()).source().orElseThrow().label()));
    for (int i : new int[] {8, 9, 10}) {
      Anticipated identified = (Anticipated) paper.body().facts().get(i).support();
      assertEquals(Optional.empty(), identified.what(), "the contention's own text says what is identified");
      assertEquals(Optional.empty(), identified.whyLikely());
      assertEquals(Optional.empty(), identified.plan());
      assertTrue(identified.source().isPresent(), "the author says where the identification of contention " + (i + 1) + " is made");
    }
    assertEquals(14, store.count("SELECT count(*) FROM supports_edge"));
  }

  @Test
  void theRegimesThatLiftPyWritesAreTheRowsThatTheAdapterWritesForTheRegimesOfTheCatalogue() throws IOException, SQLException {
    TestStore store = copyOfTheLiftedData();
    RegimeCatalogue catalogue = RegimeCatalogue.standard();
    PaperToRows toRows = new PaperToRows(catalogue);
    List<List<String>> regimes = new ArrayList<>();
    List<List<String>> excluded = new ArrayList<>();
    for (String id : List.of("CCP 128.7", "FRCP 11", "FRCP 11 + CCP 128.7")) {
      RegimeRows rows = toRows.regime(id, catalogue.find(id).orElseThrow());
      regimes.add(List.of(id, rows.regime().improperPurposeScope(), rows.regime().safeHarborDays().isPresent() ? String.valueOf(rows.regime().safeHarborDays().getAsInt()) : "NULL",
          rows.regime().sourceStatus()));
      rows.excluded().forEach(e -> excluded.add(List.of(e.regimeId(), e.category())));
    }
    assertEquals(regimes, store.rows("SELECT id, improper_purpose_scope, coalesce(safe_harbor_days, 'NULL'), source_status FROM regime ORDER BY id"));
    assertEquals(excluded.stream().sorted(Comparator.comparing((List<String> r) -> r.get(0)).thenComparing(r -> r.get(1))).toList(),
        store.rows("SELECT regime_id, category FROM regime_excluded_category ORDER BY regime_id, category"));
  }

  @Test
  void whatTheRepositoryLoadsFromTheRealDataItCanSaveAndFindAgainEqual() throws IOException, SQLException {
    TestStore store = copyOfTheLiftedData();
    Paper<? extends Regime> paper = store.repository().find(new PaperId("P1")).orElseThrow();

    TestStore target = TestStore.in(dir);
    SqlitePaperRepository other = target.repository();
    other.save(paper);
    assertEquals(paper, other.find(new PaperId("P1")).orElseThrow());
    assertEquals(List.of(), target.violatingViews(), "the rows the adapter writes for the real paper break no rule of the schema");
    assertEquals(store.count("SELECT count(*) FROM warrant"), target.count("SELECT count(*) FROM warrant"));
    assertEquals(store.count("SELECT count(*) FROM identification"), target.count("SELECT count(*) FROM identification"));
    assertEquals(store.count("SELECT count(*) FROM fact_evidence"), target.count("SELECT count(*) FROM fact_evidence"));
  }
}
