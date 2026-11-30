package io.github.metavacua.rule11.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.tngtech.archunit.core.domain.JavaClasses;

/**
 * Dependencies point inward. {@code shared} and {@code rule} import nothing of the project's other packages (a value type may carry a {@code @Provision});
 * {@code domain} imports only {@code shared} and {@code rule}; {@code document} imports only those two, and does not know the domain; {@code compose}
 * is the bridge between domain and document; {@code render} sees only the document; the model knows no renderer and no adapter; only {@code persistence}
 * touches {@code java.sql} and {@code javax.sql}; only {@code render.xml} touches StAX; and the packages are free of cycles. The rules that mention {@code persistence}
 * hold when that package is absent.
 */
class DependencyRulesTest {

  private final ArchitectureRules rules = new ArchitectureRules(MainClasses.ROOT);
  private final JavaClasses main = MainClasses.all();

  @ParameterizedTest
  @ValueSource(strings = {"shared", "rule", "domain", "document", "compose", "render"})
  void theRulesAreNotVacuousBecauseThePackagesHaveClasses(String name) {
    String prefix = MainClasses.ROOT + "." + name;
    assertTrue(main.stream().anyMatch(c -> c.getPackageName().equals(prefix) || c.getPackageName().startsWith(prefix + ".")), "the main classes have none in " + prefix);
  }

  @Test
  void theTestClassesAreNotImportedWithTheMainClasses() {
    assertFalse(main.stream().anyMatch(c -> c.getPackageName().contains(".architecture.") || c.getName().endsWith("Test") || c.getName().endsWith("Fixtures")),
        "test classes were imported with the main classes");
  }

  @Test
  void sharedImportsOnlyJavaAndRule() { rules.sharedImportsOnlyJavaAndRule().check(main); }

  @Test
  void ruleImportsOnlyJava() { rules.ruleImportsOnlyJava().check(main); }

  @Test
  void domainImportsOnlyJavaSharedAndRule() { rules.domainImportsOnlyJavaSharedAndRule().check(main); }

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
  void nothingInTheModelKnowsARendererAnAdapterOrTheWiring() { rules.nothingInTheModelKnowsARendererAnAdapterOrTheWiring().check(main); }

  @Test
  void thereAreNoCyclesBetweenPackages() { rules.noCyclesBetweenPackages().check(main); }

  @Test
  void onlyPersistenceMayUseJdbc() { rules.onlyPersistenceMayUseJdbc().check(main); }

  /**
   * No class outside {@code render.xml} is allowed to import {@code javax.xml.stream}. If one has a reason (the Akoma Ntoso renderer reads the metadata of
   * the original certification with StAX's reader), the decision is to move it into {@code render.xml} or to list its qualified name here with the reason.
   */
  // Until the custom XML tree and writer in render.xml are replaced by the JDK's own DOM and serializer (and this rule with them), the reader of the
  // original certification's metadata is the one class outside it that uses StAX.
  private static final List<String> ALLOWED_TO_USE_STAX_OUTSIDE_RENDER_XML = List.of("io.github.metavacua.rule11.render.akn.MetaReader");

  @Test
  void onlyTheXmlWriterPackageMayUseStax() { rules.xmlStreamIsUsedOnlyByTheXmlWriter(ALLOWED_TO_USE_STAX_OUTSIDE_RENDER_XML).check(main); }
}
