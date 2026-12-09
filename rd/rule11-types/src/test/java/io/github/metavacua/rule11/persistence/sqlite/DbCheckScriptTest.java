package io.github.metavacua.rule11.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.domain.Samples;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PurposeStatement;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.render.LinkPolicy;
import io.github.metavacua.rule11.render.XhtmlRenderer;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.verify.Tool;

/**
 * {@code tools/db_check.py}, the cross-check of a document against the database that it was made from, on what a selection of a paper may not be: a selection that has a contention
 * and not a contention that its text names. The program is run on the documents that the renderer writes for a selection that {@link UnsignedPaper#restrictedTo} makes (the control,
 * which it accepts) and for a selection made as it was before the references were typed (which has a contention and not the one it names, and which it finds, with both).
 * It needs {@code python3} with lxml.
 *
 * <p>The paper has two legal contentions and two factual ones: legal contention 2 names legal contention 1 and relies on fact 2, and fact 2 names fact 1; legal contention 1 relies on
 * fact 1. The facts carry the topics {@code restraint} and {@code disclosure}.
 */
class DbCheckScriptTest {

  private static final Path SCRIPT = Path.of("tools", "db_check.py");

  @BeforeEach
  void pythonWithLxmlIsNeeded() { Tool.require(Tool.PYTHON); }

  @TempDir
  Path dir;

  private static LegalContention legal(String id, int number) {
    return Samples.legal(id, number, "Legal contention " + id + " (a placeholder).", new ExistingLaw(List.of(Samples.authority("AU-DB", "A statute (a placeholder)"))));
  }

  private static FactualContention fact(String id, int number, String topic) {
    return new FactualContention(new FactId(id), number, Samples.s("Factual contention " + id + " (a placeholder)."),
        new Anticipated(Optional.of(Samples.s("what " + id + " is")), Optional.empty(), Optional.empty(), Optional.empty()), Set.of(topic));
  }

  private static UnsignedPaper<Frcp11> paper() {
    Body body = new Body(new PurposeStatement(Samples.s("This paper is a test sample.")),
        List.of(legal("DB-L1", 1), legal("DB-L2", 2)), List.of(fact("DB-F1", 1, "restraint"), fact("DB-F2", 2, "disclosure")),
        new Denials.NoneStated(Samples.s("This paper denies no factual contention (a placeholder).")),
        List.of(Samples.link("DB-L1", "DB-F1"), Samples.link("DB-L2", "DB-F2")), new NotRequired(), Optional.empty(),
        Set.of(Samples.names(Samples.legalRef("DB-L2"), Samples.legalRef("DB-L1")), Samples.names(Samples.factRef("DB-F2"), Samples.factRef("DB-F1"))));
    return UnsignedPaper.draft(new Frcp11(), Samples.header("DB", PaperCategory.PLEADING), body);
  }

  private Path database() {
    TestStore store = TestStore.in(dir);
    store.repository().save(paper());
    return store.file();
  }

  /** The XHTML of a paper, written to a file of the directory. */
  private Path write(String name, UnsignedPaper<Frcp11> paper) throws IOException {
    return Files.writeString(dir.resolve(name + ".xhtml"), new XhtmlRenderer(LinkPolicy.AS_GIVEN).render(new Rule11Composer().compose(paper)));
  }

  private static Tool.Result check(Path document, Path database, String... options) {
    List<Object> arguments = new java.util.ArrayList<>(List.of(SCRIPT, document, database, "DB"));
    arguments.addAll(List.of((Object[]) options));
    return Tool.python(arguments.toArray());
  }

  private static UnsignedPaper<Frcp11> selection(UnsignedPaper<Frcp11> paper, String... factIds) {
    return paper.restrictedTo(new PaperId("DB-SEL"), Statement.of("A selection (a placeholder)"), Set.of(java.util.Arrays.stream(factIds).map(FactId::new).toArray(FactId[]::new)));
  }

  /** The selection as it was made when nothing typed the references: the facts asked for, the legal contentions that rely on them, and nothing else. */
  private static UnsignedPaper<Frcp11> selectionThatNothingChecked(UnsignedPaper<Frcp11> paper, String... factIds) {
    Set<String> asked = Set.of(factIds);
    Body b = paper.body();
    List<FactualContention> facts = b.facts().stream().filter(f -> asked.contains(f.id().value())).toList();
    List<LegalContention> legal = b.legal().stream().filter(c -> b.links().stream().anyMatch(l -> l.legal().equals(c.id()) && asked.contains(l.fact().value()))).toList();
    return UnsignedPaper.draft(paper.regime(), paper.header().retitled(new PaperId("DB-SEL"), Statement.of("A selection (a placeholder)")),
        new Body(b.purpose(), legal, facts, b.denials(), b.links().stream().filter(l -> asked.contains(l.fact().value())).toList(), b.verification()));
  }

  // ------------------------------------------------------------------------------------------------ the control

  @Test
  void thePaperItselfAndTheSelectionsThatNameNothingOutsideThemselvesAreWhatTheDatabaseSays() throws IOException {
    Path database = database();
    assertEquals(0, check(write("paper", paper()), database).exit(), check(write("paper", paper()), database).output());

    Tool.Result both = check(write("both", selection(paper(), "DB-F1", "DB-F2")), database, "--subset", "--topics", "restraint,disclosure");
    assertEquals(0, both.exit(), both.output());
    Tool.Result first = check(write("first", selection(paper(), "DB-F1")), database, "--subset", "--topics", "restraint");
    assertEquals(0, first.exit(), first.output());
    Tool.Result bare = check(write("first", selection(paper(), "DB-F1")), database, "--subset");
    assertEquals(0, bare.exit(), bare.output());
  }

  @Test
  void theSelectionByATopicThatLeavesOutWhatNamesAContentionThatTheSelectionLacksIsWhatTheDatabaseSaysAndHasNoContentionInIt() throws IOException {
    // the topic disclosure asks for fact 2, which names fact 1; legal contention 2 relies on fact 2 and names legal contention 1: neither is kept, and the selection has neither
    UnsignedPaper<Frcp11> selection = selection(paper(), "DB-F2");
    assertEquals(List.of(), selection.body().facts());
    assertEquals(List.of(), selection.body().legal());
    Tool.Result result = check(write("none", selection), database(), "--subset", "--topics", "disclosure");
    assertEquals(0, result.exit(), result.output());
  }

  // ------------------------------------------------------------------------------------------------ the selection that was made before the references were typed

  @Test
  void aSelectionThatHasAContentionAndNotTheOneItNamesIsFoundWithEveryContentionThatNamesWhatTheSelectionLacks() throws IOException {
    Path database = database();
    UnsignedPaper<Frcp11> dangling = selectionThatNothingChecked(paper(), "DB-F2");
    assertEquals(List.of("DB-F2"), dangling.body().facts().stream().map(f -> f.id().value()).toList());
    assertEquals(List.of("DB-L2"), dangling.body().legal().stream().map(c -> c.id().value()).toList());

    Tool.Result result = check(write("dangling", dangling), database, "--subset");
    assertEquals(1, result.exit(), result.output());
    assertTrue(result.output().contains("DB-F2 names DB-F1, which the selection does not have"), result.output());
    assertTrue(result.output().contains("DB-L2 names DB-L1, which the selection does not have"), result.output());
    assertEquals(2, result.output().lines().filter(line -> line.contains("which the selection does not have")).count(), result.output());
  }

  @Test
  void theSameSelectionChecksAgainstTheTopicsAsWellAndTheSelectionThatLeavesOutWhatNamesWhatItLacksIsTheOneThatPasses() throws IOException {
    Path database = database();
    Tool.Result dangling = check(write("dangling", selectionThatNothingChecked(paper(), "DB-F2")), database, "--subset", "--topics", "disclosure");
    assertEquals(1, dangling.exit(), dangling.output());
    assertTrue(dangling.output().contains("the factual contentions of the selection are those that carry the topics disclosure"), dangling.output());
    assertTrue(dangling.output().contains("the legal contentions of the selection are those that rely on the contentions that it keeps"), dangling.output());

    Tool.Result control = check(write("control", selection(paper(), "DB-F2")), database, "--subset", "--topics", "disclosure");
    assertEquals(0, control.exit(), control.output());
  }

  @Test
  void aSelectionThatHasEveryContentionNamesNothingThatItLacks() throws IOException {
    Path database = database();
    Tool.Result whole = check(write("whole", selectionThatNothingChecked(paper(), "DB-F1", "DB-F2")), database, "--subset", "--topics", "restraint,disclosure");
    assertEquals(0, whole.exit(), "a selection that has every contention names nothing that it lacks: " + whole.output());
  }
}
