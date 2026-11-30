package io.github.metavacua.rule11.persistence.row;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.domain.factual.Detail;
import io.github.metavacua.rule11.shared.Statement;

/** The sentinel: a detail that is not stated is not text inside the model, and the store's sentinel is not a detail that can be stated. */
class StoredDetailTest {

  @Test
  void theSentinelIsADetailThatIsNotStated() {
    assertEquals(new Detail.NotStated(), StoredDetail.read("c", "not stated in the source"));
    assertEquals("not stated in the source", StoredDetail.write("c", new Detail.NotStated()));
  }

  @Test
  void anyOtherTextIsADetailThatIsStated() {
    assertEquals(new Detail.Stated(Statement.of("the witness is available")), StoredDetail.read("c", "the witness is available"));
    assertEquals("the witness is available", StoredDetail.write("c", new Detail.Stated(Statement.of("the witness is available"))));
    assertEquals(new Detail.Stated(Statement.of("Not stated in the source")), StoredDetail.read("c", "Not stated in the source"), "the sentinel is matched exactly");
  }

  @Test
  void aDetailThatSaysExactlyTheSentinelCannotBeWrittenBecauseItWouldComeBackNotStated() {
    UnstorablePaperException e = assertThrows(UnstorablePaperException.class,
        () -> StoredDetail.write("identification.plan", new Detail.Stated(Statement.of("not stated in the source"))));
    assertTrue(e.getMessage().contains("identification.plan"), e.getMessage());
  }

  @Test
  void blankTextIsNotADetail() {
    CorruptStoreException e = assertThrows(CorruptStoreException.class, () -> StoredDetail.read("identification.plan", "  "));
    assertTrue(e.getMessage().startsWith("identification.plan: "), e.getMessage());
  }
}
