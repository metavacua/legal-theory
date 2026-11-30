package io.github.metavacua.rule11.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;

/**
 * A rule that cannot fail proves nothing. The same rules are run here over deliberately bad sample classes (under {@code ...architecture.bad}, with the
 * structure of the real packages), and each must fail, naming the class that breaks it.
 */
class ArchitectureRulesHaveTeethTest {

  private static final String BAD_ROOT = MainClasses.ROOT + ".architecture.bad";
  private static final String BAD_DOMAIN = BAD_ROOT + ".domain.BadDomainTypes$";
  private static final String BAD_RENDER = BAD_ROOT + ".render.BadRenderTypes$";

  /** The sample classes are test classes, so they are imported with the tests included. */
  private static final JavaClasses BAD = new ClassFileImporter().importPackages(BAD_ROOT);

  private final ArchitectureRules rules = new ArchitectureRules(BAD_ROOT);

  private static void assertViolatedBy(ArchRule rule, String... offenders) {
    AssertionError error = assertThrows(AssertionError.class, () -> rule.check(BAD));
    for (String offender : offenders) {
      assertTrue(error.getMessage().contains(offender), "the rule failed, but not because of " + offender + ":\n" + error.getMessage());
    }
  }

  @Test
  void sharedThatImportsTheDomainIsCaught() {
    assertViolatedBy(rules.sharedImportsOnlyJavaAndRule(), BAD_ROOT + ".shared.BadSharedTypes$ImportsDomain");
  }

  @Test
  void ruleThatImportsSharedIsCaught() {
    assertViolatedBy(rules.ruleImportsOnlyJava(), BAD_ROOT + ".rule.BadRuleTypes$ImportsShared");
  }

  @Test
  void domainThatImportsARendererIsCaught() {
    assertViolatedBy(rules.domainImportsOnlyJavaSharedAndRule(), BAD_DOMAIN + "ImportsRender");
  }

  @Test
  void documentThatImportsTheDomainIsCaughtTwice() {
    assertViolatedBy(rules.documentImportsOnlyJavaSharedAndRule(), BAD_ROOT + ".document.BadDocumentTypes$ImportsDomain");
    assertViolatedBy(rules.documentDoesNotKnowTheDomain(), BAD_ROOT + ".document.BadDocumentTypes$ImportsDomain");
  }

  @Test
  void renderThatImportsTheDomainIsCaughtTwice() {
    assertViolatedBy(rules.renderImportsOnlyDocumentSharedAndRule(), BAD_RENDER + "ImportsDomain");
    assertViolatedBy(rules.renderDoesNotKnowTheDomainOrPersistence(), BAD_RENDER + "ImportsDomain");
  }

  @Test
  void composeThatImportsARendererIsCaught() {
    assertViolatedBy(rules.composeImportsOnlyDomainDocumentSharedAndRule(), BAD_ROOT + ".compose.BadComposeTypes$ImportsRender");
  }

  @Test
  void persistenceThatImportsTheDocumentIsCaught() {
    assertViolatedBy(rules.persistenceImportsOnlyDomainAndSharedAndTheirDrivers(), BAD_ROOT + ".persistence.BadPersistenceTypes$ImportsDocument");
  }

  @Test
  void aModelClassThatKnowsARendererIsCaught() {
    assertViolatedBy(rules.nothingInTheModelKnowsARendererAnAdapterOrTheWiring(), BAD_DOMAIN + "ImportsRender", BAD_ROOT + ".compose.BadComposeTypes$ImportsRender");
  }

  @Test
  void aCycleBetweenTwoPackagesIsCaught() {
    assertViolatedBy(rules.noCyclesBetweenPackages(), BAD_ROOT + ".cycle.a.CycleA", BAD_ROOT + ".cycle.b.CycleB");
  }

  @Test
  void javaSqlOutsidePersistenceIsCaught() {
    assertViolatedBy(rules.onlyPersistenceMayUseJdbc(), BAD_DOMAIN + "UsesSql");
  }

  @Test
  void xmlOutsideRenderIsCaughtWhicheverWayItIsUsedAndXmlInRenderIsNot() {
    AssertionError error = assertThrows(AssertionError.class, () -> rules.xmlIsUsedOnlyByRender().check(BAD));
    for (String offender : List.of("UsesDom", "UsesJaxp", "UsesSax")) {
      assertTrue(error.getMessage().contains(BAD_DOMAIN + offender), "the rule failed, but not because of " + offender + ":\n" + error.getMessage());
    }
    assertFalse(error.getMessage().contains(BAD_RENDER + "UsesXml"), "the render packages may use XML:\n" + error.getMessage());
  }

  @Test
  void aPublicMutableFieldIsCaught() {
    assertViolatedBy(rules.noPublicMutableField(), BAD_DOMAIN + "PublicMutableField");
  }

  @Test
  void mutableStaticStateIsCaught() {
    assertViolatedBy(rules.noMutableStaticStateInTheModelAndItsAdapters(), BAD_DOMAIN + "MutableStatic");
  }

  @Test
  void aPlainClassInTheDomainIsCaught() {
    assertViolatedBy(rules.domainAndDocumentTypesAreRecordsEnumsInterfacesAndAnnotations(List.of()), BAD_DOMAIN + "PlainClass", BAD_DOMAIN + "Circle");
  }

  @Test
  void aListedPlainClassIsLetThroughAndNoOtherIs() {
    ArchRule rule = rules.domainAndDocumentTypesAreRecordsEnumsInterfacesAndAnnotations(List.of(BAD_DOMAIN + "PlainClass"));
    AssertionError error = assertThrows(AssertionError.class, () -> rule.check(BAD));
    assertTrue(!error.getMessage().contains("PlainClass is a plain class") && error.getMessage().contains("Circle is a plain class"), error.getMessage());
  }

  @Test
  void aSealedInterfaceThatPermitsAClassIsCaught() {
    assertViolatedBy(rules.sealedInterfacesPermitOnlyRecordsEnumsAndFurtherInterfaces(), BAD_DOMAIN + "Circle");
  }

  @Test
  void aNamespaceOfStaticMethodsIsCaughtUnlessItIsListed() {
    assertViolatedBy(rules.staticOnlyClassesAreOnlyTheListedHelpers(List.of()), BAD_DOMAIN + "Statics");
    // Statics is the only namespace among the samples, so once it is listed nothing is left to violate the rule.
    rules.staticOnlyClassesAreOnlyTheListedHelpers(List.of(BAD_DOMAIN + "Statics")).check(BAD);
  }

  @Test
  void aNameThatEndsInUtilHelperManagerOrImplIsCaught() {
    assertViolatedBy(rules.noClassIsNamedUtilHelperManagerOrImpl(), BAD_DOMAIN + "StringUtil", BAD_DOMAIN + "JobHelper", BAD_DOMAIN + "TaskManager", BAD_DOMAIN + "PaperRepositoryImpl");
  }

  @Test
  void aRendererThatCanBeExtendedIsCaught() {
    assertViolatedBy(rules.renderersAreFinalClasses(), BAD_RENDER + "LooseRenderer");
  }

  @Test
  void aRepositoryThatCanBeExtendedIsCaught() {
    assertViolatedBy(rules.repositoriesAreFinalClasses(), BAD_ROOT + ".persistence.BadPersistenceTypes$LooseRepository");
  }
}
