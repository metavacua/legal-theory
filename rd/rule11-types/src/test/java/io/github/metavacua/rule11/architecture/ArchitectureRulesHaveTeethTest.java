package io.github.metavacua.rule11.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.architecture.bad.shared.BadSharedTypes;

/**
 * A rule that cannot fail proves nothing. The same rules are run here over deliberately bad sample classes (under {@code ...architecture.bad}, with the
 * structure of the real packages), and each must fail, naming the class that breaks it; and the samples that a rule must let through are not named.
 */
class ArchitectureRulesHaveTeethTest {

  private static final String BAD_ROOT = MainClasses.ROOT + ".architecture.bad";
  private static final String BAD_DOMAIN = BAD_ROOT + ".domain.BadDomainTypes$";
  private static final String BAD_RENDER = BAD_ROOT + ".render.BadRenderTypes$";
  private static final String BAD_ROW = BAD_ROOT + ".persistence.row.BadRowTypes$";
  private static final String BAD_SQLITE = BAD_ROOT + ".persistence.sqlite.BadSqliteTypes$";

  /** The sample classes are test classes: the directory of class files that one of them was loaded from holds them, and the root names where they are. */
  private static final Classes BAD = Classes.under(Classes.directoryOf(BadSharedTypes.class), BAD_ROOT);

  private final ArchitectureRules rules = new ArchitectureRules(BAD_ROOT);

  /** The message of the failure of the rule over the samples. */
  private static String failure(Rule rule) { return assertThrows(AssertionError.class, () -> rule.check(BAD)).getMessage(); }

  private static void assertViolatedBy(Rule rule, String... offenders) {
    String message = failure(rule);
    for (String offender : offenders) assertTrue(message.contains(offender), "the rule failed, but not because of " + offender + ":\n" + message);
  }

  private static void assertDoesNotReport(Rule rule, String... samples) {
    String message = failure(rule);
    for (String sample : samples) assertFalse(message.contains(sample), "the rule reported " + sample + ", which it must let through:\n" + message);
  }

  @Test
  void aRuleThatSelectsNoClassFailsBecauseItProvesNothing() {
    ArchitectureRules elsewhere = new ArchitectureRules(BAD_ROOT + ".nowhere");
    assertTrue(assertThrows(AssertionError.class, () -> elsewhere.sharedImportsOnlyJavaAndRule().check(BAD)).getMessage().contains("no class is selected"));
    assertTrue(assertThrows(AssertionError.class, () -> elsewhere.renderImportsOnlyDocumentSharedAndRule().check(BAD)).getMessage().contains("no class is selected"));
    elsewhere.persistenceImportsOnlyDomainAndSharedAndTheirDrivers().check(BAD);
    elsewhere.renderersAreFinalClasses().check(BAD);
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
  void domainThatReachesARendererOnlyThroughItsCodeIsCaughtWhicheverWayItIsWritten() {
    List<String> ways = List.of("NewInBody", "CastInBody", "GenericArgument", "LambdaInBody", "ThrowsClause", "ClassLiteral", "Annotated");
    String message = failure(rules.domainImportsOnlyJavaSharedAndRule());
    for (String way : ways) assertTrue(message.contains(BAD_DOMAIN + way + " depends on " + BAD_RENDER), "a reference by " + way + " was not found:\n" + message);
    String model = failure(rules.nothingInTheModelKnowsARendererAnAdapterOrTheWiring());
    for (String way : ways) assertTrue(model.contains(BAD_DOMAIN + way + " depends on " + BAD_RENDER), "a reference by " + way + " was not found by the rule about the whole model:\n" + model);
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
  void renderThatImportsPersistenceIsCaughtByThreeRulesAndTheWiringThatDoesIsNot() {
    assertViolatedBy(rules.renderImportsOnlyDocumentSharedAndRule(), BAD_RENDER + "ImportsPersistence");
    assertViolatedBy(rules.renderDoesNotKnowTheDomainOrPersistence(), BAD_RENDER + "ImportsPersistence");
    assertViolatedBy(rules.nothingOutsidePersistenceAndTheWiringKnowsPersistence(), BAD_RENDER + "ImportsPersistence");
    assertDoesNotReport(rules.nothingOutsidePersistenceAndTheWiringKnowsPersistence(), BAD_ROOT + ".app.BadAppTypes$KnowsPersistence", BAD_ROW, BAD_SQLITE);
  }

  @Test
  void composeThatImportsARendererIsCaught() {
    assertViolatedBy(rules.composeImportsOnlyDomainDocumentSharedAndRule(), BAD_ROOT + ".compose.BadComposeTypes$ImportsRender");
  }

  @Test
  void persistenceThatImportsTheDocumentIsCaughtTwice() {
    assertViolatedBy(rules.persistenceImportsOnlyDomainAndSharedAndTheirDrivers(), BAD_ROOT + ".persistence.BadPersistenceTypes$ImportsDocument");
    assertViolatedBy(rules.persistenceDoesNotKnowTheDocumentTheComposerOrTheRenderers(), BAD_ROOT + ".persistence.BadPersistenceTypes$ImportsDocument");
  }

  @Test
  void thePureHalfOfPersistenceThatKnowsTheDriverOrTheAdapterIsCaught() {
    assertViolatedBy(rules.thePureHalfOfPersistenceKnowsNoDatabaseAndNotTheAdapter(), BAD_ROW + "UsesTheDriver", BAD_ROW + "ImportsTheAdapter");
    assertDoesNotReport(rules.thePureHalfOfPersistenceKnowsNoDatabaseAndNotTheAdapter(), BAD_ROW + "Fine");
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
  void aClassThatIsNotOnACycleIsNotReportedAsOne() {
    // shared and rule lead into the cycle between domain and render (and persistence and document) and the wiring and compose lead into it, and nothing leads back
    assertDoesNotReport(rules.noCyclesBetweenPackages(), BAD_ROOT + ".shared.BadSharedTypes$ImportsDomain", BAD_ROOT + ".rule.BadRuleTypes$ImportsShared",
        BAD_ROOT + ".compose.BadComposeTypes$ImportsRender", BAD_ROOT + ".app.BadAppTypes$KnowsPersistence");
  }

  @Test
  void javaSqlOutsidePersistenceIsCaught() {
    assertViolatedBy(rules.onlyPersistenceMayUseJdbc(), BAD_DOMAIN + "UsesSql");
    assertDoesNotReport(rules.onlyPersistenceMayUseJdbc(), BAD_ROW, BAD_SQLITE);
  }

  @Test
  void javaSqlInPersistenceButOutsideTheAdaptersPackageIsCaughtAndInTheAdaptersPackageIsNot() {
    assertViolatedBy(rules.onlyThePackageOfTheSqliteAdapterMayUseJdbc(), BAD_DOMAIN + "UsesSql", BAD_ROW + "UsesTheDriver");
    assertDoesNotReport(rules.onlyThePackageOfTheSqliteAdapterMayUseJdbc(), BAD_SQLITE);
  }

  @Test
  void aDomainThatUsesJavaSqlIsCaught() {
    assertViolatedBy(rules.domainDoesNotKnowADatabase(), BAD_DOMAIN + "UsesSql");
  }

  @Test
  void xmlOutsideRenderIsCaughtWhicheverWayItIsUsedAndXmlInRenderIsNot() {
    String message = failure(rules.xmlIsUsedOnlyByRender());
    for (String offender : List.of("UsesDom", "UsesJaxp", "UsesSax")) {
      assertTrue(message.contains(BAD_DOMAIN + offender), "the rule failed, but not because of " + offender + ":\n" + message);
    }
    assertFalse(message.contains(BAD_RENDER + "UsesXml"), "the render packages may use XML:\n" + message);
  }

  @Test
  void aPublicMutableFieldIsCaught() {
    assertViolatedBy(rules.noPublicMutableField(), BAD_DOMAIN + "PublicMutableField.count");
  }

  @Test
  void mutableStaticStateIsCaught() {
    assertViolatedBy(rules.noMutableStaticStateInTheModelAndItsAdapters(), BAD_DOMAIN + "MutableStatic.counter");
  }

  @Test
  void aPlainClassInTheDomainIsCaught() {
    assertViolatedBy(rules.domainAndDocumentTypesAreRecordsEnumsInterfacesAndAnnotations(List.of()), BAD_DOMAIN + "PlainClass", BAD_DOMAIN + "Circle");
  }

  @Test
  void aListedPlainClassIsLetThroughAndNoOtherIs() {
    String message = failure(rules.domainAndDocumentTypesAreRecordsEnumsInterfacesAndAnnotations(List.of(BAD_DOMAIN + "PlainClass")));
    assertTrue(!message.contains("PlainClass is a plain class") && message.contains("Circle is a plain class"), message);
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
