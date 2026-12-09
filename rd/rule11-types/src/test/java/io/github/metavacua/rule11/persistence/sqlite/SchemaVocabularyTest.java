package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.domain.denial.DenialBasis;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.EvidenceKind;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactSupport;
import io.github.metavacua.rule11.domain.legal.ArgumentMode;
import io.github.metavacua.rule11.domain.legal.AuthorityKind;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.legal.Warrant;
import io.github.metavacua.rule11.domain.paper.LinkBasis;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.ImproperPurposeScope;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.regime.SourceStatus;
import io.github.metavacua.rule11.domain.signature.Signer;
import io.github.metavacua.rule11.domain.signature.Verification;
import io.github.metavacua.rule11.persistence.PersistenceFixtures;
import io.github.metavacua.rule11.shared.StructureId;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The vocabularies of the model are lists in the CHECK constraints of the schema, and the alternatives of a sealed type are the values of a discriminator
 * column. The two are written twice, in Java and in SQL, so a constant or an alternative that is added to one and not the other is caught here, and not by a
 * row that fails to save or to load.
 */
class SchemaVocabularyTest {

  @TempDir
  Path dir;

  private static final Pattern QUOTED = Pattern.compile("'([^']*)'");

  /** The values of the {@code column IN (...)} constraint of a table (the list: what follows its closing parenthesis is another condition of the constraint). */
  private Set<String> listedBy(String table, String column) throws SQLException {
    String ddl = TestStore.in(dir).strings("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = '" + table + "'").get(0);
    for (String expression : SchemaChecks.declaredIn(ddl)) {
      if (!expression.startsWith(column + " IN (")) continue;
      Set<String> values = new TreeSet<>();
      Matcher quoted = QUOTED.matcher(expression.substring(0, expression.indexOf(')') + 1));
      while (quoted.find()) values.add(quoted.group(1));
      return values;
    }
    throw new AssertionError(table + "." + column + " has no IN constraint");
  }

  private static Set<String> namesOf(Class<? extends Enum<?>> vocabulary) {
    return Arrays.stream(vocabulary.getEnumConstants()).map(Enum::name).collect(Collectors.toCollection(TreeSet::new));
  }

  private static String constantOf(Class<?> alternative) {
    String name = alternative.getSimpleName().replaceAll("Paper$", "");
    return name.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
  }

  private static Set<String> alternativesOf(Class<?> sealed, Map<Class<?>, String> aliases) {
    Set<String> names = new TreeSet<>();
    for (Class<?> alternative : sealed.getPermittedSubclasses()) names.add(aliases.getOrDefault(alternative, constantOf(alternative)));
    return names;
  }

  @Test
  void everyVocabularyOfTheModelIsTheListOfItsConstraint() throws SQLException {
    assertEquals(namesOf(PaperCategory.class), listedBy("paper", "category"));
    assertEquals(namesOf(PaperCategory.class), listedBy("regime_excluded_category", "category"));
    assertEquals(namesOf(ContentionKind.class), listedBy("legal_contention", "kind"));
    assertEquals(namesOf(ArgumentMode.class), listedBy("warrant", "mode"));
    assertEquals(namesOf(AuthorityKind.class), listedBy("authority", "kind"));
    assertEquals(namesOf(EvidenceKind.class), listedBy("evidence", "kind"));
    assertEquals(namesOf(LinkBasis.class), listedBy("supports_edge", "basis"));
    assertEquals(namesOf(ImproperPurposeScope.class), listedBy("regime", "improper_purpose_scope"));
    assertEquals(namesOf(SourceStatus.class), listedBy("regime", "source_status"));
  }

  @Test
  void theIdsThatTheStructureOfADocumentUsesAreTheListOfTheCheckOfEveryTableThatHasAnIdThatThePaperHolds() throws SQLException {
    Set<String> structure = Arrays.stream(StructureId.values()).map(StructureId::value).collect(Collectors.toCollection(TreeSet::new));
    for (String table : List.of("paper", "legal_contention", "factual_contention", "denial")) {
      assertEquals(structure, listedBy(table, "id NOT"), table + ": the ids that the structure of a document uses, which no id of the table may be");
    }
    // the paragraph of a signer is a family and not a list: it is the same pattern in Java and in each CHECK
    String ddl = TestStore.in(dir).strings("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'denial'").get(0);
    assertTrue(SchemaChecks.declaredIn(ddl).stream().anyMatch(e -> e.contains("NOT (id GLOB 'a_signer_[0-9]*' AND id NOT GLOB 'a_signer_*[^0-9]*')")), ddl);
  }

  @Test
  void everyAlternativeOfASealedTypeIsAValueOfItsDiscriminator() throws SQLException {
    assertEquals(alternativesOf(Paper.class, Map.of()), listedBy("paper", "state"));
    assertEquals(alternativesOf(Verification.class, Map.of()), listedBy("paper", "verification"));
    assertEquals(alternativesOf(Signer.class, Map.of()), listedBy("signer", "kind"));
    assertEquals(alternativesOf(DenialBasis.class, Map.of()), listedBy("denial", "basis"));
    assertEquals(alternativesOf(Warrant.class, Map.of(NonfrivolousArgument.class, "ARGUMENT")), listedBy("warrant", "kind"));
  }

  @Test
  void theAlternativesThatTheSchemaSaysWithRowsAndNotWithAColumnAreTheOnesTheModelHas() {
    // Denials: none stated or listed (the statement column and the rows of denial); FactSupport: evidenced or anticipated (the rows of fact_evidence)
    assertEquals(Set.of("None", "NoneStated", "Some"), Arrays.stream(Denials.class.getPermittedSubclasses()).map(Class::getSimpleName).collect(Collectors.toSet()));
    assertEquals(Set.of("Evidenced", "Anticipated"), Arrays.stream(FactSupport.class.getPermittedSubclasses()).map(Class::getSimpleName).collect(Collectors.toSet()));
  }

  @Test
  void theFixturesOfThePersistenceTestsUseEveryValueOfEveryVocabularyThatAPaperUnderRule11CanHold() {
    List<Paper<Frcp11>> papers = List.of(PersistenceFixtures.rich(), PersistenceFixtures.unsigned("VA"), PersistenceFixtures.signed("VB"), Fixtures.everyKind(),
        Fixtures.smallest(), Fixtures.signed(Fixtures.everyKind()));
    Set<PaperCategory> categories = EnumSet.noneOf(PaperCategory.class);
    Set<ContentionKind> kinds = EnumSet.noneOf(ContentionKind.class);
    Set<ArgumentMode> modes = EnumSet.noneOf(ArgumentMode.class);
    Set<AuthorityKind> authorityKinds = EnumSet.noneOf(AuthorityKind.class);
    Set<EvidenceKind> evidenceKinds = EnumSet.noneOf(EvidenceKind.class);
    Set<LinkBasis> bases = EnumSet.noneOf(LinkBasis.class);
    for (var paper : papers) {
      categories.add(paper.header().category());
      for (var contention : paper.body().legal()) {
        kinds.add(contention.kind());
        for (Warrant warrant : contention.warrants()) {
          switch (warrant) {
            case ExistingLaw existing -> existing.authorities().forEach(a -> authorityKinds.add(a.kind()));
            case NonfrivolousArgument argument -> {
              modes.add(argument.mode());
              argument.anchors().forEach(a -> authorityKinds.add(a.kind()));
            }
          }
        }
      }
      for (var fact : paper.body().facts()) {
        switch (fact.support()) {
          case Evidenced evidenced -> evidenced.evidence().forEach(l -> evidenceKinds.add(l.item().kind()));
          case Anticipated anticipated -> { }
        }
      }
      paper.body().links().forEach(l -> bases.add(l.basis()));
    }
    Set<PaperCategory> storable = EnumSet.complementOf(EnumSet.copyOf(PaperCategory.DISCOVERY));   // Rule 11(d): a paper of the other five cannot be built under Rule 11
    assertEquals(storable, categories);
    assertEquals(EnumSet.allOf(ContentionKind.class), kinds);
    assertEquals(EnumSet.allOf(ArgumentMode.class), modes);
    assertEquals(EnumSet.allOf(AuthorityKind.class), authorityKinds);
    assertEquals(EnumSet.allOf(EvidenceKind.class), evidenceKinds);
    assertEquals(EnumSet.allOf(LinkBasis.class), bases);
  }
}
