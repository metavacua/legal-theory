package io.github.metavacua.rule11.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.DocumentWalk;
import io.github.metavacua.rule11.document.Heading;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.report.MappingReport.Element;
import io.github.metavacua.rule11.report.MappingReport.Kind;
import io.github.metavacua.rule11.rule.Disposition;
import io.github.metavacua.rule11.rule.Outline;
import io.github.metavacua.rule11.rule.OutlineRow;
import io.github.metavacua.rule11.rule.ProvisionId;
import io.github.metavacua.rule11.rule.RuleText;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The enumerated mapping of Rule 11 to Java. It is written to {@code target/generated/mapping.md}, and it is asserted: every modelled phrase, content
 * requirement, event record and scope row is carried by at least one element; no external act of a court, a movant or a signer is carried by any element
 * (those acts are not modelled as behaviour); every caption that a document uses is quoted by a {@code RuleWords} constant; and every id an annotation
 * names is a row of the outline.
 */
class MappingReportTest {

  private static final Outline OUTLINE = Outline.load();
  private static final String ROOT = "io.github.metavacua.rule11";

  private static final com.tngtech.archunit.core.domain.JavaClasses MAIN =
      new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT);

  private static final MappingReport REPORT = MappingReport.of(MAIN, OUTLINE, captionsUsedByTheComposedDocuments());

  /** The captions of the rule whose words head a part of a document composed by the composer, from the fixtures: found in the documents, not assumed. */
  private static Set<ProvisionId> captionsUsedByTheComposedDocuments() {
    Rule11Composer composer = new Rule11Composer();
    List<Document<? extends SignaturePart>> documents = List.of(
        composer.compose(Fixtures.everyKind()), composer.compose(Fixtures.signed(Fixtures.everyKind())), composer.compose(Fixtures.smallest()));
    Set<ProvisionId> used = EnumSet.noneOf(ProvisionId.class);
    for (Document<? extends SignaturePart> document : documents) {
      for (Heading heading : new DocumentWalk(document).headings()) {
        String text = RuleText.normaliseKeepingCase(heading.text());
        for (OutlineRow row : OUTLINE.rows()) {
          if (row.disposition() != Disposition.CAPTION) continue;
          String words = RuleText.normaliseKeepingCase(row.phrase()).replaceAll("\\.$", "");
          if (text.equals(words) || text.endsWith(" " + words)) used.add(ProvisionId.of(row.id()));
        }
      }
    }
    return used;
  }

  private static Optional<Element> find(String qualifiedNameStart) {
    return REPORT.carriers().stream().filter(e -> e.name().equals(qualifiedNameStart) || e.name().startsWith(qualifiedNameStart + "<")).findFirst();
  }

  private static Element expect(String qualifiedNameStart, Kind kind, ProvisionId... provisions) {
    Element e = find(qualifiedNameStart).orElseThrow(() -> new AssertionError(qualifiedNameStart + " carries no provision, or is not in the mapping"));
    assertEquals(kind, e.kind(), qualifiedNameStart + " is a " + e.kind().label());
    assertEquals(List.of(provisions), e.provisions(), qualifiedNameStart + " carries");
    return e;
  }

  // ------------------------------------------------------------------------------------------------ the four assertions of the brief

  @Test
  void everyModelledContentRequirementEventRecordAndScopeRowIsCarriedByAtLeastOneElement() {
    List<String> notCarried = new ArrayList<>();
    for (OutlineRow row : OUTLINE.rows()) {
      boolean mustBeCarried = switch (row.disposition()) {
        case MODELLED, CONTENT_REQUIREMENT, EVENT_RECORD, SCOPE -> true;
        case CAPTION, EXTERNAL_ACT -> false;
      };
      if (mustBeCarried && REPORT.carriersOf(ProvisionId.of(row.id())).isEmpty()) notCarried.add(row.id() + " " + row.disposition());
    }
    assertEquals(List.of(), notCarried, "rows that no element carries by @Provision");
  }

  @Test
  void noExternalActRowIsCarriedByAnyElementOrQuotedByTheWordsOfADocument() {
    int externalActs = 0;
    for (OutlineRow row : OUTLINE.rows()) {
      if (row.disposition() != Disposition.EXTERNAL_ACT) continue;
      externalActs++;
      ProvisionId id = ProvisionId.of(row.id());
      assertEquals(List.of(), REPORT.carriersOf(id).stream().map(Element::name).toList(), row.id() + " is an act of a court, a movant or a signer: it is not modelled as behaviour");
      assertEquals(List.of(), REPORT.quotationsOf(id), row.id() + " must not be quoted in a document");
    }
    assertEquals(11, externalActs, "the eleven phrases of the rule that are acts");
  }

  @Test
  void everyCaptionRowThatADocumentUsesIsQuotedByARuleWordsConstant() {
    // The documents head subdivisions (a) and (b) with the rule's captions; found in the composed headings, then each must be a RuleWords quotation.
    assertEquals(EnumSet.of(ProvisionId.A_CAPTION, ProvisionId.B_CAPTION), REPORT.captionsUsed(), "the captions that the headings of a composed document use");
    for (ProvisionId id : REPORT.captionsUsed()) {
      OutlineRow row = OUTLINE.row(id);
      assertEquals(Disposition.CAPTION, row.disposition());
      assertTrue(REPORT.captionIsQuoted(row), row.id() + " ('" + row.phrase() + "') is used by a document and quoted by no RuleWords constant");
    }
  }

  @Test
  void everyProvisionIdThatAnAnnotationNamesIsARowOfTheOutline() {
    for (Element e : REPORT.carriers()) {
      for (ProvisionId id : e.provisions()) assertTrue(OUTLINE.find(id.id()).isPresent(), e.name() + " names " + id + ", which the outline does not have");
    }
    assertFalse(REPORT.carriers().isEmpty());
  }

  @Test
  void theReportHasNoProblem() {
    assertEquals(List.of(), REPORT.problems());
  }

  // ------------------------------------------------------------------------------------------------ the enumerated list

  @Test
  void theEnumeratedListGivesTheKindAndTheProvisionsOfInterfacesClassesRecordsEnumsAndObjects() {
    // interfaces: sealed, and open
    expect(ROOT + ".domain.paper.Paper", Kind.SEALED_INTERFACE, ProvisionId.A_S1_PAPER, ProvisionId.B_LEAD_PRESENTING);
    expect(ROOT + ".domain.legal.Warrant", Kind.SEALED_INTERFACE, ProvisionId.B_2_EXISTING, ProvisionId.B_2_ARGUMENT);
    expect(ROOT + ".domain.factual.FactSupport", Kind.SEALED_INTERFACE, ProvisionId.B_3_SUPPORT, ProvisionId.B_3_IDENTIFIED, ProvisionId.B_3_ANTICIPATED);
    expect(ROOT + ".domain.denial.DenialBasis", Kind.SEALED_INTERFACE, ProvisionId.B_4_WARRANTED, ProvisionId.B_4_IDENTIFIED, ProvisionId.B_4_BELIEF);
    expect(ROOT + ".domain.signature.Signer", Kind.SEALED_INTERFACE, ProvisionId.A_S1_SIGNED, ProvisionId.A_S1_UNREP, ProvisionId.B_LEAD_CERTIFIER);
    expect(ROOT + ".domain.signature.Verification", Kind.SEALED_INTERFACE, ProvisionId.A_S3);
    expect(ROOT + ".domain.event.ChallengedUnit", Kind.SEALED_INTERFACE, ProvisionId.C_2_S2_UNITS);
    expect(ROOT + ".document.signature.SignaturePart", Kind.SEALED_INTERFACE, ProvisionId.A_CAPTION, ProvisionId.A_S1_SIGNED, ProvisionId.A_S3, ProvisionId.A_S4_UNSIGNED);
    expect(ROOT + ".domain.regime.Regime", Kind.INTERFACE, ProvisionId.T_TITLE, ProvisionId.D_S1);
    expect(ROOT + ".domain.regime.HasSafeHarbor", Kind.INTERFACE, ProvisionId.C_2_S2_PERIOD);
    expect(ROOT + ".domain.regime.Rule11", Kind.INTERFACE, ProvisionId.T_TITLE);
    // records
    expect(ROOT + ".domain.paper.UnsignedPaper", Kind.RECORD, ProvisionId.A_S4_UNSIGNED);
    expect(ROOT + ".domain.paper.SignedPaper", Kind.RECORD, ProvisionId.A_S1_SIGNED, ProvisionId.A_S1_UNREP);
    expect(ROOT + ".domain.regime.Frcp11", Kind.RECORD, ProvisionId.T_TITLE, ProvisionId.B_1_PURPOSE, ProvisionId.C_2_S2_PERIOD, ProvisionId.D_S1);
    expect(ROOT + ".domain.event.SanctionsMotion", Kind.RECORD, ProvisionId.C_2_S1);
    expect(ROOT + ".domain.event.SanctionOrder", Kind.RECORD, ProvisionId.C_6_S1);
    expect(ROOT + ".shared.NonEmpty", Kind.RECORD, ProvisionId.B_2_CONTENTIONS, ProvisionId.A_S1_SIGNED);
    // enums
    expect(ROOT + ".domain.regime.PaperCategory", Kind.ENUM, ProvisionId.A_S1_PAPER, ProvisionId.D_S1);
    expect(ROOT + ".domain.certification.PresentingAct", Kind.ENUM, ProvisionId.B_LEAD_ACTS);
    expect(ROOT + ".domain.legal.ArgumentMode", Kind.ENUM, ProvisionId.B_2_MODES);
    // objects: static final constants
    expect(ROOT + ".domain.regime.Frcp11.SAFE_HARBOR", Kind.OBJECT, ProvisionId.C_2_S2_PERIOD);
    expect(ROOT + ".domain.regime.Frcp11.EXCLUDED_RULES", Kind.OBJECT, ProvisionId.D_S1);
    expect(ROOT + ".domain.regime.Frcp11.EXCLUDED_CATEGORIES", Kind.OBJECT, ProvisionId.D_S1);
    // a generic type is named with its type parameters
    assertTrue(REPORT.carriers().stream().anyMatch(e -> e.name().equals(ROOT + ".domain.paper.Paper<R extends Regime>")), "Paper is listed with its type parameter and its bound");
    // the kinds of the elements that carry provisions: all but plain classes appear
    for (Kind kind : List.of(Kind.INTERFACE, Kind.SEALED_INTERFACE, Kind.RECORD, Kind.ENUM, Kind.OBJECT)) {
      assertTrue(REPORT.carriers().stream().anyMatch(e -> e.kind() == kind), "no " + kind.label() + " carries a provision");
    }
  }

  @Test
  void aClassThatIsAPlainClassIsKnownByItsKindAndCarriesNoProvision() {
    // The design has no plain class that models a phrase of the rule: RegimeCatalogue, Clauses and Rule11Composer are classes, and carry none.
    assertEquals(List.of(), REPORT.carriers().stream().filter(e -> e.kind() == Kind.CLASS).toList());
    List<String> classes = REPORT.typesWithoutProvision().stream().filter(e -> e.kind() == Kind.CLASS).map(Element::name).toList();
    assertTrue(classes.contains(ROOT + ".domain.regime.RegimeCatalogue"), classes.toString());
    assertTrue(classes.contains(ROOT + ".document.Clauses"), classes.toString());
    assertTrue(classes.contains(ROOT + ".shared.Checks"), classes.toString());
    assertTrue(classes.contains(ROOT + ".compose.Rule11Composer"), classes.toString());
  }

  @Test
  void everyOutlineRowHasItsRowInTheCoverageTableWithTheElementsThatCarryItAndTheWordsThatQuoteIt() {
    String md = REPORT.markdown();
    for (OutlineRow row : OUTLINE.rows()) {
      String line = md.lines().filter(l -> l.startsWith("| " + row.id() + " | " + row.disposition() + " | ")).findFirst()
          .orElseThrow(() -> new AssertionError("no row for " + row.id() + " with the disposition " + row.disposition()));
      for (Element e : REPORT.carriersOf(ProvisionId.of(row.id()))) assertTrue(line.contains(e.kind().label() + " `" + e.name() + "`"), row.id() + " is carried by " + e.name() + ": " + line);
      REPORT.quotationsOf(ProvisionId.of(row.id())).forEach(w -> assertTrue(line.contains("`" + w.name() + "`"), row.id() + " is quoted by " + w + ": " + line));
    }
    assertTrue(md.contains("| a.s1.signed | MODELLED |"));
    assertTrue(md.contains("| a.s4.act | EXTERNAL_ACT |"));
    assertTrue(md.contains("NOT MODELLED"));
    assertTrue(md.contains("Outline rows by disposition: {CAPTION=11, MODELLED=27, EXTERNAL_ACT=11, EVENT_RECORD=3, CONTENT_REQUIREMENT=2, SCOPE=1}"));
  }

  @Test
  void everyElementThatCarriesAProvisionIsInTheEnumeratedTableOfItsKind() {
    String md = REPORT.markdown();
    for (Kind kind : Kind.values()) {
      assertTrue(md.contains("## " + kind.heading() + " (" + REPORT.carriers().stream().filter(e -> e.kind() == kind).count() + ")"), "the section of the " + kind.label() + " elements");
    }
    for (Element e : REPORT.carriers()) assertTrue(md.contains("`" + e.name() + "`"), e.name() + " is not in the report");
  }

  // ------------------------------------------------------------------------------------------------ the file

  @Test
  void theReportIsWrittenToTargetGeneratedMappingMdAndIsTheSameEachTime() throws IOException {
    Path file = Path.of(System.getProperty("basedir", "."), "target", "generated", "mapping.md");
    Files.createDirectories(file.getParent());
    Files.writeString(file, REPORT.markdown(), StandardCharsets.UTF_8);
    assertEquals(REPORT.markdown(), Files.readString(file, StandardCharsets.UTF_8));
    MappingReport again = MappingReport.of(MAIN, OUTLINE, captionsUsedByTheComposedDocuments());
    assertEquals(REPORT.markdown(), again.markdown(), "the same classes give the same report");
    assertTrue(Files.size(file) > 10_000, "the report is the whole table");
  }

  // ------------------------------------------------------------------------------------------------ the report can see a defect

  @Test
  void aModelledRowThatNoElementCarriesIsReported() {
    // The outline with the act "The court must strike" turned into a modelled phrase: nothing carries it, so the report must say so.
    Outline altered = withDisposition("a.s4.act", Disposition.MODELLED);
    List<String> problems = MappingReport.of(MAIN, altered, REPORT.captionsUsed()).problems();
    assertTrue(problems.stream().anyMatch(p -> p.startsWith("a.s4.act (MODELLED) is not carried")), problems.toString());
  }

  @Test
  void aCarriedRowThatTheOutlineCallsAnExternalActIsReported() {
    // The outline with "The paper must state the signer's address ..." turned into an act of a court: types carry it, so the report must say so.
    Outline altered = withDisposition("a.s2", Disposition.EXTERNAL_ACT);
    List<String> problems = MappingReport.of(MAIN, altered, REPORT.captionsUsed()).problems();
    assertTrue(problems.stream().anyMatch(p -> p.startsWith("a.s2 is an external act, and is carried by")), problems.toString());
  }

  @Test
  void aQuotedExternalActIsReported() {
    // The outline with "Representations to the Court." turned into an act: RuleWords quotes it as a heading, which the document must not do.
    Outline altered = withDisposition("b.caption", Disposition.EXTERNAL_ACT);
    List<String> problems = MappingReport.of(MAIN, altered, REPORT.captionsUsed()).problems();
    assertTrue(problems.stream().anyMatch(p -> p.startsWith("b.caption is an external act, and is quoted by")), problems.toString());
  }

  @Test
  void aCaptionThatADocumentUsesAndNoWordsQuoteIsReported() {
    // The captions of (c) are not used by the documents; if they were, nothing quotes them.
    Set<ProvisionId> used = EnumSet.copyOf(REPORT.captionsUsed());
    used.add(ProvisionId.C_CAPTION);
    List<String> problems = MappingReport.of(MAIN, OUTLINE, used).problems();
    assertEquals(List.of("c.caption is a caption that a document uses, and no RuleWords constant quotes it"), problems);
  }

  @Test
  void aRowThatTheEnumDoesNotKnowIsReported() {
    List<OutlineRow> rows = new ArrayList<>(OUTLINE.rows());
    rows.add(new OutlineRow("e.s1", Disposition.MODELLED, "a phrase of a rule that does not exist", "an invented row"));
    List<String> problems = MappingReport.of(MAIN, new Outline(rows), REPORT.captionsUsed()).problems();
    assertEquals(List.of("the outline row e.s1 has no constant in ProvisionId"), problems);
  }

  private static Outline withDisposition(String id, Disposition disposition) {
    List<OutlineRow> rows = OUTLINE.rows().stream()
        .map(r -> r.id().equals(id) ? new OutlineRow(r.id(), disposition, r.phrase(), r.note()) : r)
        .toList();
    return new Outline(rows);
  }
}
