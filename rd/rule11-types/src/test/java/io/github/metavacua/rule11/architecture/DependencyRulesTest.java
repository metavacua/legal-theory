package io.github.metavacua.rule11.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.metavacua.rule11.persistence.sqlite.SqlitePaperRepository;

/**
 * Dependencies point inward. {@code shared} and {@code rule} import nothing of the project's other packages (a value type may carry a {@code @Provision});
 * {@code domain} imports only {@code shared} and {@code rule}; {@code document} imports only those two, and does not know the domain; {@code compose}
 * is the bridge between domain and document; {@code render} sees only the document; the model knows no renderer and no adapter; only {@code persistence}
 * touches {@code java.sql} and {@code javax.sql}, and within it only {@code persistence.sqlite}, while {@code persistence.row} (the rows and the mappers
 * between rows and the model) knows no database and no adapter; nothing but the wiring and persistence itself knows persistence; only {@code render} touches
 * the JDK's XML ({@code javax.xml}, the DOM and SAX); and the packages are free of cycles. The rules that mention {@code persistence} and may select none hold
 * when that package is absent.
 */
class DependencyRulesTest {

  private final ArchitectureRules rules = new ArchitectureRules(MainClasses.ROOT);
  private final Classes main = MainClasses.all();

  @ParameterizedTest
  @ValueSource(strings = {"shared", "rule", "domain", "document", "compose", "render", "persistence.row", "persistence.sqlite"})
  void theRulesAreNotVacuousBecauseThePackagesHaveClasses(String name) {
    assertTrue(main.all().stream().anyMatch(c -> Dependencies.matches(MainClasses.ROOT + "." + name + "..", c.getPackageName())), "the main classes have none in " + MainClasses.ROOT + "." + name);
  }

  @Test
  void theTestClassesAreNotAmongTheMainClasses() {
    assertFalse(main.all().stream().anyMatch(c -> c.getPackageName().contains(".architecture.") || c.getName().endsWith("Test") || c.getName().endsWith("Fixtures")),
        "test classes were read with the main classes");
  }

  @Test
  void theAdapterDoesUseJdbcSoTheRulesAboutJdbcAreAboutSomething() {
    for (String jdbc : new String[] {"javax.sql", "java.sql"}) {
      assertTrue(main.dependenciesOf(SqlitePaperRepository.class).stream().anyMatch(name -> Dependencies.packageOf(name).equals(jdbc)), "the adapter depends on " + jdbc);
    }
  }

  @Test
  void sharedImportsOnlyJavaAndRule() { rules.sharedImportsOnlyJavaAndRule().check(main); }

  @Test
  void ruleImportsOnlyJava() { rules.ruleImportsOnlyJava().check(main); }

  @Test
  void domainImportsOnlyJavaSharedAndRule() { rules.domainImportsOnlyJavaSharedAndRule().check(main); }

  @Test
  void domainDoesNotKnowADatabase() { rules.domainDoesNotKnowADatabase().check(main); }

  @Test
  void documentImportsOnlyJavaSharedAndRule() { rules.documentImportsOnlyJavaSharedAndRule().check(main); }

  @Test
  void documentDoesNotKnowTheDomain() { rules.documentDoesNotKnowTheDomain().check(main); }

  @Test
  void renderImportsOnlyDocumentSharedAndRule() { rules.renderImportsOnlyDocumentSharedAndRule().check(main); }

  @Test
  void renderDoesNotKnowTheDomainOrPersistence() { rules.renderDoesNotKnowTheDomainOrPersistence().check(main); }

  @Test
  void composeImportsOnlyDomainDocumentSharedAndRule() { rules.composeImportsOnlyDomainDocumentSharedAndRule().check(main); }

  @Test
  void persistenceImportsOnlyDomainAndSharedAndTheirDrivers() { rules.persistenceImportsOnlyDomainAndSharedAndTheirDrivers().check(main); }

  @Test
  void persistenceDoesNotKnowTheDocumentTheComposerOrTheRenderers() { rules.persistenceDoesNotKnowTheDocumentTheComposerOrTheRenderers().check(main); }

  @Test
  void thePureHalfOfPersistenceKnowsNoDatabaseAndNotTheAdapter() { rules.thePureHalfOfPersistenceKnowsNoDatabaseAndNotTheAdapter().check(main); }

  @Test
  void nothingInTheModelKnowsARendererAnAdapterOrTheWiring() { rules.nothingInTheModelKnowsARendererAnAdapterOrTheWiring().check(main); }

  @Test
  void nothingOutsidePersistenceAndTheWiringKnowsPersistence() { rules.nothingOutsidePersistenceAndTheWiringKnowsPersistence().check(main); }

  @Test
  void thereAreNoCyclesBetweenPackages() { rules.noCyclesBetweenPackages().check(main); }

  @Test
  void onlyPersistenceMayUseJdbc() { rules.onlyPersistenceMayUseJdbc().check(main); }

  @Test
  void onlyThePackageOfTheSqliteAdapterMayUseJdbc() { rules.onlyThePackageOfTheSqliteAdapterMayUseJdbc().check(main); }

  @Test
  void onlyRenderMayUseXml() { rules.xmlIsUsedOnlyByRender().check(main); }
}
