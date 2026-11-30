package io.github.metavacua.rule11.domain;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.function.Executable;

/** Dynamic tests for "this is refused": one test for each way of building something wrong, named for the way. */
public final class Refusals {

  private Refusals() { }

  /** A test that the construction throws exactly this kind of exception. */
  public static DynamicTest refused(String what, Class<? extends Throwable> type, Executable construction) {
    return dynamicTest(what, () -> assertThrows(type, construction, what + " must be refused with " + type.getSimpleName()));
  }

  /** A test that the construction throws this kind of exception, and that its message contains this text. */
  public static DynamicTest refused(String what, Class<? extends Throwable> type, String messageContains, Executable construction) {
    return dynamicTest(what, () -> {
      Throwable thrown = assertThrows(type, construction, what + " must be refused with " + type.getSimpleName());
      assertTrue(thrown.getMessage() != null && thrown.getMessage().contains(messageContains),
          "the message of the refusal of '" + what + "' must say '" + messageContains + "', but it is: " + thrown.getMessage());
    });
  }
}
