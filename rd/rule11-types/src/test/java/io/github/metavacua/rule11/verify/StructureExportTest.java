package io.github.metavacua.rule11.verify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import io.github.metavacua.rule11.document.Node;
import io.github.metavacua.rule11.document.Sentence;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignedPart;
import io.github.metavacua.rule11.document.signature.UnsignedPart;

/**
 * The grammar and the table of the document's structure are generated from the Java types, and the copies committed under {@code spec/} must be what the
 * types give: a change to the types that is not followed by a change to the grammar fails the build. To accept a change, regenerate the copies with
 * {@code mvn -Dtest=StructureExportTest -Drule11.update=true test}, read the difference, and commit it.
 */
class StructureExportTest {

  private static final Path SPEC = Path.of("spec");
  private static final Path TARGET = Path.of("target");

  private final Structure structure = new StructureExporter().export(Document.class);

  @Test
  void theCommittedGrammarAndTableAreWhatTheTypesGive() throws IOException {
    String rng = new RelaxNgWriter().write(structure);
    String tsv = new StructureTsv().write(structure);
    Files.createDirectories(TARGET);
    Files.writeString(TARGET.resolve("rule11-document.rng"), rng);
    Files.writeString(TARGET.resolve("document-structure.tsv"), tsv);
    if (Boolean.getBoolean("rule11.update")) {
      Files.writeString(SPEC.resolve("rule11-document.rng"), rng);
      Files.writeString(SPEC.resolve("document-structure.tsv"), tsv);
      return;
    }
    assertSame("spec/rule11-document.rng", Files.readString(SPEC.resolve("rule11-document.rng")), rng);
    assertSame("spec/document-structure.tsv", Files.readString(SPEC.resolve("document-structure.tsv")), tsv);
  }

  @Test
  void theGeneratedFilesDoNotDependOnTheRun() {
    assertEquals(new RelaxNgWriter().write(structure), new RelaxNgWriter().write(new StructureExporter().export(Document.class)));
    assertEquals(new StructureTsv().write(structure), new StructureTsv().write(new StructureExporter().export(Document.class)));
  }

  @Test
  void theDocumentHasOneVariantForEachStateOfItsSignaturePart() {
    List<String> states = structure.variants().stream().map(Structure.RootVariant::state).toList();
    assertEquals(List.of("signed", "unsigned"), states);
    assertEquals(SignedPart.class, structure.variants().toList().get(0).argument());
    assertEquals(UnsignedPart.class, structure.variants().toList().get(1).argument());
  }

  @Test
  void everyNodeAndEverySentenceRecordOfTheDocumentIsReachedByTheWalk() throws Exception {
    List<String> missed = new ArrayList<>();
    Path classes = TARGET.resolve("classes/io/github/metavacua/rule11/document");
    try (Stream<Path> files = Files.walk(classes)) {
      for (Path file : files.filter(f -> f.toString().endsWith(".class")).sorted().toList()) {
        String relative = TARGET.resolve("classes").relativize(file).toString();
        String name = relative.substring(0, relative.length() - ".class".length()).replace('/', '.');
        Class<?> type = Class.forName(name);
        boolean structural = type.isRecord() && (Node.class.isAssignableFrom(type) || Sentence.class.isAssignableFrom(type));
        if (structural && structure.definitions().stream().noneMatch(d -> d.type() == type)) missed.add(name);
      }
    }
    assertTrue(missed.isEmpty(), "node and sentence records that the walk from Document does not reach, so that no grammar describes them: " + missed);
  }

  @Test
  void everyKindOfStructureIsPresent() {
    assertTrue(structure.nodes().size() >= 20, "the nodes of the document");
    assertTrue(structure.sentences().size() >= 20, "the sentences of the document");
    assertTrue(!structure.groups().isEmpty(), "the groups of sentences and of nodes");
    assertTrue(!structure.choices().isEmpty(), "the sealed interfaces");
  }

  private static void assertSame(String name, String committed, String generated) {
    if (committed.equals(generated)) return;
    String[] a = committed.split("\n", -1);
    String[] b = generated.split("\n", -1);
    int i = 0;
    while (i < a.length && i < b.length && a[i].equals(b[i])) i++;
    String first = i < a.length ? a[i] : "(end of file)";
    String now = i < b.length ? b[i] : "(end of file)";
    throw new AssertionError(name + " is not what the Java types give (first difference at line " + (i + 1) + ").\n  committed: " + first + "\n  generated: " + now
        + "\nRegenerate with: mvn -Dtest=StructureExportTest -Drule11.update=true test   and commit the difference after reading it.");
  }
}
