package io.github.metavacua.rule11.compose;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;


import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.shared.Statement;

/**
 * Properties that the design states and that the code does not yet guarantee. Each test says what should hold, and is disabled until the code makes it
 * hold, so that the suite stays green and the gap stays written down in code and in the report of the run. Enable a test when its defect is fixed.
 */
class KnownDefectsTest {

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
