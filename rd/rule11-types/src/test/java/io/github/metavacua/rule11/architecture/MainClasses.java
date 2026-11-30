package io.github.metavacua.rule11.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/** The main classes of the project, imported once: the architecture rules are about the model and its adapters, not about their tests. */
final class MainClasses {

  /** The root package of the project. */
  static final String ROOT = "io.github.metavacua.rule11";

  private static final JavaClasses ALL = new ClassFileImporter()
      .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
      .importPackages(ROOT);

  private MainClasses() { }

  static JavaClasses all() { return ALL; }
}
