package io.github.metavacua.rule11.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.paper.Paper;
import io.github.metavacua.rule11.domain.paper.PaperContent;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Regime;
import io.github.metavacua.rule11.domain.regime.RegimeCatalogue;
import io.github.metavacua.rule11.domain.regime.Rule11;
import io.github.metavacua.rule11.persistence.sqlite.SqlitePaperRepository;
import io.github.metavacua.rule11.render.FileRelativeLinks;
import io.github.metavacua.rule11.render.LinkPolicy;
import io.github.metavacua.rule11.render.MarkdownRenderer;
import io.github.metavacua.rule11.render.Renderer;
import io.github.metavacua.rule11.render.XhtmlRenderer;
import io.github.metavacua.rule11.render.akn.AknMeta;
import io.github.metavacua.rule11.render.akn.AknOptions;
import io.github.metavacua.rule11.render.akn.AknRenderer;
import io.github.metavacua.rule11.render.akn.MetaReference;
import io.github.metavacua.rule11.shared.Statement;

/**
 * Writes a paper that is in the database, and selections of it, in every format. This is the wiring of the project: it knows the store, the composer and
 * the renderers, and nothing of the model knows it.
 *
 * <p>Usage: {@code Main <data.sqlite> <output directory> <original certification.akn.xml> <repository root> <matter directory> <proponent> <paper id> <name> [<suffix>=<topics>=<title>]...}.
 * The metadata of the Akoma Ntoso is carried from the original certification, and {@code proponent} names the element of it that describes whoever presents
 * the paper (the {@code eId} of a person in the metadata). The matter directory is in the repository, as a path from its root, and holds the original certification: the links of
 * the paper are paths from the root of the repository, or URIs, and the relative references of the metadata that is carried are relative to the matter directory. The XHTML holds
 * the links as they are, and the Akoma Ntoso holds each relative to the output directory ({@link FileRelativeLinks}), so that they resolve from the files that are written there.
 * The paper is written as {@code <name>.md}, {@code <name>.xhtml} and {@code <name>.akn.xml}. Each selection is the paper restricted to the factual
 * contentions that carry any of the comma-separated topics, and the legal contentions that rely on them, less every contention that names one that the selection does not keep
 * ({@link UnsignedPaper#restrictedTo}), written the same way as
 * {@code <name>-<suffix>}; its title is the author's, given here, as the rule gives a paper no title of its own.
 */
public final class Main {

  private Main() { }

  public static void main(String[] args) throws IOException {
    if (args.length < 8) {
      System.err.println("usage: Main <data.sqlite> <output directory> <original certification.akn.xml> <repository root> <matter directory> <proponent> <paper id> <name> [<suffix>=<topics>=<title>]...");
      System.exit(2);
    }
    Path database = Path.of(args[0]).toAbsolutePath();
    Path out = Path.of(args[1]);
    AknMeta meta = AknMeta.read(Path.of(args[2]));
    Path root = Path.of(args[3]);
    Path matterDirectory = root.resolve(args[4]);
    String proponent = args[5];
    PaperId id = new PaperId(args[6]);
    String name = args[7];

    SqlitePaperRepository papers = new SqlitePaperRepository("jdbc:sqlite:" + database, RegimeCatalogue.standard());
    Paper<? extends Regime> paper = papers.find(id).orElseThrow(() -> new IllegalArgumentException("no paper " + id + " in " + database));

    List<Renderer> renderers = List.of(new MarkdownRenderer(), new XhtmlRenderer(LinkPolicy.AS_GIVEN),
        new AknRenderer(meta, new AknOptions(Optional.of(new MetaReference(proponent)), new FileRelativeLinks(root, out), new FileRelativeLinks(matterDirectory, out))));
    Rule11Composer composer = new Rule11Composer();
    Files.createDirectories(out);

    write(out, name, renderers, composer, paper);

    for (int i = 8; i < args.length; i++) {
      String[] selection = args[i].split("=", 3);
      if (selection.length != 3) throw new IllegalArgumentException("a selection is <suffix>=<topics>=<title>: " + args[i]);
      if (!(paper instanceof UnsignedPaper<? extends Regime> unsigned)) {
        System.out.println("not written: " + selection[0] + " (only an unsigned paper has selections: a selection is another paper, and the signature belongs to the one it was made from)");
        continue;
      }
      Set<FactId> facts = unsigned.body().factsOnTopics(Set.copyOf(Arrays.asList(selection[1].split(","))));
      UnsignedPaper<? extends Regime> selected = unsigned.restrictedTo(new PaperId(id + "-" + selection[0]), Statement.of(selection[2]), facts);
      write(out, name + "-" + selection[0], renderers, composer, selected);
    }
  }

  /**
   * The document of a paper that came from a store, whose regime is known only as a {@link Regime}: present if the regime is a Rule 11 regime, empty if it is not (the
   * words of such a paper's rule have not been read). The paper is rebuilt with the regime at its narrower type, so that no unchecked cast is needed.
   */
  public static Optional<Document<? extends SignaturePart>> documentOf(Rule11Composer composer, Paper<? extends Regime> paper) {
    return switch (paper) {
      case UnsignedPaper<? extends Regime> u when u.regime() instanceof Rule11 r -> Optional.<Document<? extends SignaturePart>>of(composer.compose(UnsignedPaper.draft(r, u.header(), u.body())));
      case SignedPaper<? extends Regime> s when s.regime() instanceof Rule11 r ->
          Optional.<Document<? extends SignaturePart>>of(composer.compose(new SignedPaper<>(new PaperContent<>(r, s.header(), s.body()), s.signature())));
      case UnsignedPaper<? extends Regime> u -> Optional.empty();
      case SignedPaper<? extends Regime> s -> Optional.empty();
    };
  }

  /** Composes the paper and writes its document in each format; a paper under a regime whose words are not loaded has no document, and is reported. */
  private static void write(Path out, String name, List<Renderer> renderers, Rule11Composer composer, Paper<? extends Regime> paper) throws IOException {
    Optional<Document<? extends SignaturePart>> document = documentOf(composer, paper);
    if (document.isEmpty()) {
      System.out.println("no document: the regime of " + name + " is not one whose wording is loaded");
      return;
    }
    List<String> written = new ArrayList<>();
    for (Renderer renderer : renderers) {
      Path file = out.resolve(name + "." + renderer.extension());
      Files.writeString(file, renderer.render(document.get()), StandardCharsets.UTF_8);
      written.add(file.getFileName().toString());
    }
    System.out.println(name + ": " + String.join(", ", written));
  }
}
