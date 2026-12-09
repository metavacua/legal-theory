package io.github.metavacua.rule11.verify;

import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Says, when the whole test run ends, how many tests were skipped for want of a program ({@link Tool#missing}), if any were: the one place a person who opted
 * out with {@code -Drule11.external=skip} is told, loudly and once, that the checks were not made. It is a JUnit extension that JUnit finds by itself
 * ({@code META-INF/services/org.junit.jupiter.api.extension.Extension}, switched on in {@code junit-platform.properties}). The report is a resource that
 * the root of the run holds in its store and closes when the run is over, and a shutdown hook would not do: surefire does not read what a JVM prints while it
 * is exiting.
 */
public final class ToolReport implements BeforeAllCallback {

  @Override
  public void beforeAll(ExtensionContext context) {
    AutoCloseable report = () -> {
      if (!Tool.skipped().isEmpty()) System.err.println(Tool.skippedReport());
    };
    context.getRoot().getStore(ExtensionContext.Namespace.GLOBAL).computeIfAbsent(ToolReport.class, key -> report);
  }
}
