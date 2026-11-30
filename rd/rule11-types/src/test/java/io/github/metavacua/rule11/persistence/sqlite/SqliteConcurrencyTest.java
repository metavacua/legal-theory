package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;

/**
 * Several connections at once. SQLite lets one of them write at a time; a save takes the write lock before it looks at anything, so that two saves of one paper
 * cannot both find that the paper is not there.
 */
class SqliteConcurrencyTest {

  @TempDir
  Path dir;

  /** Runs the tasks at the same moment on as many threads, and returns what each gave: a result or the exception it threw. */
  private static List<Object> together(List<Callable<Object>> tasks) throws InterruptedException {
    ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<Object>> futures = new ArrayList<>();
      for (Callable<Object> task : tasks) futures.add(pool.submit(() -> {
        start.await();
        return task.call();
      }));
      start.countDown();
      List<Object> outcomes = new ArrayList<>();
      for (Future<Object> future : futures) {
        try {
          outcomes.add(future.get(60, TimeUnit.SECONDS));
        } catch (ExecutionException e) {
          outcomes.add(e.getCause());
        } catch (java.util.concurrent.TimeoutException e) {
          outcomes.add(e);
        }
      }
      return outcomes;
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void papersSavedAtTheSameTimeAreAllStoredWhole() throws InterruptedException {
    TestStore store = TestStore.in(dir);
    List<Callable<Object>> saves = new ArrayList<>();
    for (int i = 0; i < 6; i++) {
      String id = "CP" + i;
      saves.add(() -> {
        store.repository().save(PersistenceFixtures.unsigned(id));
        return id;
      });
    }
    List<Object> outcomes = together(saves);
    assertEquals(List.of("CP0", "CP1", "CP2", "CP3", "CP4", "CP5"), outcomes);
    for (int i = 0; i < 6; i++)
      assertEquals(PersistenceFixtures.unsigned("CP" + i), store.repository().find(new PaperId("CP" + i)).orElseThrow());
  }

  @Test
  void ofTwoSavesOfOnePaperIdOneIsStoredAndTheOtherIsToldItIsThere() throws Exception {
    for (int round = 0; round < 5; round++) {
      TestStore store = TestStore.in(dir);
      Paper<Frcp11> one = PersistenceFixtures.unsigned("CQ");
      Paper<Frcp11> other = PersistenceFixtures.signed("CQ");
      List<Object> outcomes = together(List.of(() -> {
        store.repository().save(one);
        return "one";
      }, () -> {
        store.repository().save(other);
        return "other";
      }));
      long stored = outcomes.stream().filter(o -> o instanceof String).count();
      long refused = outcomes.stream().filter(o -> o instanceof DuplicatePaperException).count();
      assertEquals(1, stored, outcomes.toString());
      assertEquals(1, refused, outcomes.toString());
      Paper<?> found = store.repository().find(new PaperId("CQ")).orElseThrow();
      assertTrue(found.equals(one) || found.equals(other), "the stored paper is one of the two, whole");
      assertEquals(outcomes.contains("one") ? one : other, found, "and it is the one whose save returned");
    }
  }
}
