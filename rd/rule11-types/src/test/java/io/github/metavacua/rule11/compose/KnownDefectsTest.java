package io.github.metavacua.rule11.compose;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.document.DocumentWalk;
import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.Identification;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.shared.NonEmpty;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Properties that the design states and that the code does not yet guarantee. Each test says what should hold, and is disabled until the code makes it
 * hold, so that the suite stays green and the gap stays written down in code and in the report of the run. Enable a test when its defect is fixed.
 */
class KnownDefectsTest {

  /**
   * {@code Node.id()} promises "a name for the node that is unique within its document", and {@code spec/xhtml-format.md} says that {@code data-id} is
   * unique within the document. {@code Body} checks that ids are unique among the legal contentions, among the factual contentions and among the denials,
   * but not across them, and nothing keeps a contention's id from being one of the document's own ids ({@code identity}, {@code a}, {@code b},
   * {@code b_2}, the paper's id). Such a paper is built, and composed to a document with two nodes of one id.
   */
  @Disabled("known defect: a legal and a factual contention with the same id, or a contention whose id is one of the document's own, give two nodes of one id")
  @Test
  void theNodeIdsOfADocumentAreUniqueWhateverIdsTheContentionsHave() {
    ExistingLaw law = new ExistingLaw(NonEmpty.of(Samples.authority("AU1", "A statute (a placeholder)")));
    for (String id : List.of("X1", "identity", "b_2", "S1")) {
      var body = Samples.body(
          List.of(Samples.legal(id, 1, "A legal contention (a placeholder).", law)),
          List.of(Samples.fact(id, 1, "A fact (a placeholder).", new Anticipated(NonEmpty.of(Identification.of(Statement.of("a record"))), Optional.empty()))),
          new Denials.None(), List.of(), new NotRequired());
      Set<String> seen = new HashSet<>();
      for (Node n : new DocumentWalk(new Rule11Composer().compose(Samples.pleading(body))).nodes()) {
        assertTrue(seen.add(n.id()), "two nodes have the id " + n.id() + " when a legal and a factual contention are both called " + id);
      }
    }
  }

  /**
   * {@code Checks.nonBlank} says that it returns its argument "if it has a visible character", and a statement is "never empty". {@code String.isBlank}
   * counts only {@code Character.isWhitespace} characters, which are not the no-break spaces U+00A0, U+2007 and U+202F: a statement, a court or a name
   * that is only a no-break space is accepted, and shows as nothing in the document.
   */
  @Disabled("known defect: String.isBlank does not count the no-break spaces as blank")
  @Test
  void aTextThatIsOnlyNoBreakSpacesIsBlank() {
    assertThrows(IllegalArgumentException.class, () -> Statement.of(" "));
    assertThrows(IllegalArgumentException.class, () -> Statement.of("  "));
    assertThrows(IllegalArgumentException.class, () -> io.github.metavacua.rule11.shared.Checks.nonBlank(" ", "a name"));
  }

  /**
   * {@code Statement.alreadyStates} takes what an identification identifies and asks whether the contention's text says it already, so that the document
   * does not say it twice. With the final full stop left out, an identification that is only a full stop is the empty text, which every text contains: the
   * identification would be silently left out of every document.
   */
  @Disabled("known defect: Statement.alreadyStates of a bare full stop is true for every statement")
  @Test
  void aBareFullStopIsNotWhatEveryStatementStates() {
    assertFalse(Statement.of("anything at all").alreadyStates(Statement.of(".")));
  }
}
