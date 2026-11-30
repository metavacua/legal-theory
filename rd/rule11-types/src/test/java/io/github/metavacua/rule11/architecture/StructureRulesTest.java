package io.github.metavacua.rule11.architecture;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;

/**
 * The shape of the types: data is records; a closed set of alternatives is a sealed interface of records; no public mutable field and no mutable static
 * state; no namespace of static methods except a few stateless helpers; no class named for what it is not (a Util, a Helper, a Manager, an Impl); and a
 * seam, such as {@code Renderer}, is implemented by final classes.
 */
class StructureRulesTest {

  /**
   * The plain classes that domain and document may have, and why. {@code RegimeCatalogue} is the catalogue of the regimes that a store may name: a
   * small immutable object that holds a map and answers two questions, so it is not data. {@code Clauses} lays out the clauses of the rule's sentences:
   * the stateless helper that design rule 4 allows.
   */
  private static final List<String> PLAIN_CLASSES_OF_DOMAIN_AND_DOCUMENT = List.of(
      MainClasses.ROOT + ".domain.regime.RegimeCatalogue",
      MainClasses.ROOT + ".document.Clauses");

  /**
   * The stateless helpers that are namespaces of static methods, and why. {@code Checks} and {@code XmlChars} are the checks that value types share
   * in their compact constructors; {@code Clauses} is the layout of clauses. Nothing else is a namespace.
   */
  private static final List<String> STATELESS_HELPERS = List.of(
      MainClasses.ROOT + ".shared.Checks",
      MainClasses.ROOT + ".shared.XmlChars",
      MainClasses.ROOT + ".document.Clauses");

  private final ArchitectureRules rules = new ArchitectureRules(MainClasses.ROOT);
  private final JavaClasses main = MainClasses.all();

  @Test
  void noClassHasAPublicMutableField() { rules.noPublicMutableField().check(main); }

  @Test
  void noStaticFieldOfTheModelTheComposerOrTheRenderersIsMutable() { rules.noMutableStaticStateInTheModelAndItsAdapters().check(main); }

  @Test
  void everyTypeOfDomainAndDocumentIsARecordAnEnumAnInterfaceOrAnAnnotation() {
    rules.domainAndDocumentTypesAreRecordsEnumsInterfacesAndAnnotations(PLAIN_CLASSES_OF_DOMAIN_AND_DOCUMENT).check(main);
  }

  @Test
  void theListedPlainClassesExist() {
    // A listed class that does not exist is a stale exception, and would let a class of that name through if one came back.
    for (String name : PLAIN_CLASSES_OF_DOMAIN_AND_DOCUMENT) org.junit.jupiter.api.Assertions.assertTrue(main.contain(name), name + " is listed as allowed and is not there");
    for (String name : STATELESS_HELPERS) org.junit.jupiter.api.Assertions.assertTrue(main.contain(name), name + " is listed as allowed and is not there");
  }

  @Test
  void everySealedInterfacePermitsOnlyRecordsEnumsAndInterfaces() { rules.sealedInterfacesPermitOnlyRecordsEnumsAndFurtherInterfaces().check(main); }

  @Test
  void noClassIsANamespaceOfStaticMethodsExceptTheListedHelpers() { rules.staticOnlyClassesAreOnlyTheListedHelpers(STATELESS_HELPERS).check(main); }

  @Test
  void noClassIsNamedUtilHelperManagerOrImpl() { rules.noClassIsNamedUtilHelperManagerOrImpl().check(main); }

  @Test
  void everyRendererIsAFinalClass() { rules.renderersAreFinalClasses().check(main); }

  @Test
  void everyRepositoryIsAFinalClass() { rules.repositoriesAreFinalClasses().check(main); }
}
