package io.github.metavacua.rule11.persistence;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * The dependency rule for persistence: the model does not know the adapter; the pure part of persistence (rows, and the mappers between rows and the model)
 * does not know a database; only {@code persistence.sqlite} imports {@code java.sql} and {@code javax.sql}; and persistence imports no library that is not
 * the JDK's (the JDBC driver is loaded at run time and never imported).
 */
class PersistenceArchitectureTest {

  private static final String ROOT = "io.github.metavacua.rule11";
  private static final String PERSISTENCE = ROOT + ".persistence..";
  private static final String SQLITE = ROOT + ".persistence.sqlite..";
  private static final String ROW = ROOT + ".persistence.row..";
  private static final String[] DATABASE_LIBRARIES = {"java.sql..", "javax.sql..", "org.sqlite.."};

  private static JavaClasses classes;

  @BeforeAll
  static void importTheClassesOfTheBuild() {
    classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT);
  }

  @Test
  void theClassesOfPersistenceWereImported() {
    assertTrue(classes.stream().anyMatch(c -> c.getPackageName().equals(ROOT + ".persistence.sqlite")), "persistence.sqlite");
    assertTrue(classes.stream().anyMatch(c -> c.getPackageName().equals(ROOT + ".persistence.row")), "persistence.row");
    assertTrue(classes.stream().anyMatch(c -> c.getPackageName().equals(ROOT + ".domain.paper")), "domain.paper");
  }

  @Test
  void onlyThePackageOfTheSqliteAdapterImportsJavaSql() {
    noClasses().that().resideOutsideOfPackage(SQLITE).should().dependOnClassesThat().resideInAnyPackage(DATABASE_LIBRARIES).check(classes);
  }

  @Test
  void theAdapterDoesImportThemSoTheRuleAboveIsAboutSomething() {
    var repository = classes.get(io.github.metavacua.rule11.persistence.sqlite.SqlitePaperRepository.class);
    assertTrue(repository.getDirectDependenciesFromSelf().stream().anyMatch(d -> d.getTargetClass().getPackageName().equals("javax.sql")), "javax.sql");
    assertTrue(repository.getDirectDependenciesFromSelf().stream().anyMatch(d -> d.getTargetClass().getPackageName().equals("java.sql")), "java.sql");
  }

  @Test
  void nothingOutsidePersistenceKnowsPersistence() {
    noClasses().that().resideOutsideOfPackages(PERSISTENCE, ROOT + ".app..").should().dependOnClassesThat().resideInAPackage(PERSISTENCE).check(classes);
  }

  @Test
  void persistenceDependsOnTheModelAndOnNothingThatIsAboveIt() {
    classes().that().resideInAPackage(PERSISTENCE).should().onlyDependOnClassesThat()
        .resideInAnyPackage("java..", "javax.sql..", PERSISTENCE, ROOT + ".domain..", ROOT + ".shared..", ROOT + ".rule..")
        .check(classes);
  }

  @Test
  void thePureHalfOfPersistenceKnowsNoDatabaseAndNotTheAdapter() {
    classes().that().resideInAPackage(ROW).should().onlyDependOnClassesThat()
        .resideInAnyPackage("java..", ROW, ROOT + ".domain..", ROOT + ".shared..", ROOT + ".rule..")
        .check(classes);
  }

  @Test
  void theModelDoesNotKnowTheDocumentsTheComposerOrTheRenderersAndPersistenceDoesNotEither() {
    noClasses().that().resideInAPackage(PERSISTENCE).should().dependOnClassesThat()
        .resideInAnyPackage(ROOT + ".document..", ROOT + ".compose..", ROOT + ".render..").check(classes);
    noClasses().that().resideInAPackage(ROOT + ".domain..").should().dependOnClassesThat().resideInAnyPackage(DATABASE_LIBRARIES).check(classes);
  }
}
