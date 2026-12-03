package io.github.metavacua.rule11.verify;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import io.github.metavacua.rule11.compose.Rule11Composer;
import io.github.metavacua.rule11.document.paper.Document;
import io.github.metavacua.rule11.document.signature.SignaturePart;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PurposeStatement;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.render.LinkPolicy;
import io.github.metavacua.rule11.render.MarkdownRenderer;
import io.github.metavacua.rule11.render.XhtmlRenderer;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.Fixtures;

/**
 * The control documents of the verification: documents that every oracle must accept, because they are what the composer makes of the fixtures. They are
 * {@code Fixtures.everyKind()} unsigned and signed, {@code Fixtures.smallest()} unsigned and signed, and a paper that states that it has no denials,
 * unsigned and signed, which the fixtures do not cover (it is the one alternative of (b)(4) that they lack). Each is written as XHTML and as Markdown,
 * for the Python tools to read.
 */
public final class ControlDocuments {

  /** A control: the name of its files, and its document. */
  public record Control(String name, Document<? extends SignaturePart> document) { }

  private final Rule11Composer composer = new Rule11Composer();
  private final XhtmlRenderer xhtml = new XhtmlRenderer(LinkPolicy.AS_GIVEN);
  private final MarkdownRenderer markdown = new MarkdownRenderer();

  /** The controls, in a fixed order. */
  public List<Control> all() {
    UnsignedPaper<Frcp11> everyKind = Fixtures.everyKind();
    UnsignedPaper<Frcp11> smallest = Fixtures.smallest();
    UnsignedPaper<Frcp11> noneStated = noneStated();
    return List.of(
        new Control("fixture-unsigned", composer.compose(everyKind)),
        new Control("fixture-signed", composer.compose(Fixtures.signed(everyKind))),
        new Control("smallest", composer.compose(smallest)),
        new Control("smallest-signed", composer.compose(Fixtures.signed(smallest))),
        new Control("none-stated", composer.compose(noneStated)),
        new Control("none-stated-signed", composer.compose(signedByOneParty(noneStated))));
  }

  /** The names of the controls, in the order of {@link #all()}. */
  public List<String> names() { return all().stream().map(Control::name).toList(); }

  /** Writes {@code <name>.xhtml} and {@code <name>.md} for each control into the directory, which it creates. */
  public void write(Path directory) throws IOException {
    Files.createDirectories(directory);
    for (Control c : all()) {
      writeAtomically(directory.resolve(c.name() + ".xhtml"), xhtml.render(c.document()));
      writeAtomically(directory.resolve(c.name() + ".md"), markdown.render(c.document()));
    }
  }

  /** The tests that write the controls may run in the same build; a reader sees a whole file or the one before it. */
  private static void writeAtomically(Path file, String content) throws IOException {
    Path temporary = Files.createTempFile(file.getParent(), file.getFileName().toString(), ".tmp");
    Files.writeString(temporary, content);
    Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
  }

  /** A motion with one legal contention warranted by existing law, no factual contention, and the statement that it denies none. */
  private static UnsignedPaper<Frcp11> noneStated() {
    LegalContention only = new LegalContention(new ContentionId("FX-L9"), 1, ContentionKind.OTHER, Optional.empty(),
        Statement.of("The fixture contention is warranted by a statute that exists only to be typed."), List.of(new ExistingLaw(List.of(Fixtures.STATUTE))));
    Body body = new Body(new PurposeStatement(Statement.of("This paper is a test fixture.")), List.of(only), List.of(),
        new Denials.NoneStated(Statement.of("This paper denies no factual contention.")), List.of(), new NotRequired());
    Header header = new Header(new PaperId("FX2"), PaperCategory.WRITTEN_MOTION, Statement.of("A fixture motion that denies nothing"), Optional.of(new Court("The fixture court (a placeholder)")),
        Statement.of("Example v. Example (a placeholder)"), Statement.of("An unrepresented fixture (a placeholder)"), LocalDate.of(2000, 1, 1));
    return UnsignedPaper.draft(new Frcp11(), header, body);
  }

  /** The paper signed by one unrepresented party, over the digest of its own content. */
  private SignedPaper<Frcp11> signedByOneParty(UnsignedPaper<Frcp11> paper) {
    UnrepresentedParty party = new UnrepresentedParty("C. Fixture (a placeholder)",
        new ContactDetails("3 Fixture Way, Fixtureville (not an address)", "party@example.invalid", "+0 000 000 0003"));
    return paper.sign(new Signature(List.of(party), LocalDate.of(2000, 1, 3), composer.compose(paper).contentDigest()));
  }
}
