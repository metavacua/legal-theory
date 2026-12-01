package io.github.metavacua.rule11.render.akn;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.factual.Anticipated;
import io.github.metavacua.rule11.domain.factual.EvidenceId;
import io.github.metavacua.rule11.domain.factual.EvidenceItem;
import io.github.metavacua.rule11.domain.factual.EvidenceKind;
import io.github.metavacua.rule11.domain.factual.EvidenceLink;
import io.github.metavacua.rule11.domain.factual.Evidenced;
import io.github.metavacua.rule11.domain.factual.FactId;
import io.github.metavacua.rule11.domain.factual.FactualContention;
import io.github.metavacua.rule11.domain.factual.SourceRef;
import io.github.metavacua.rule11.domain.legal.ArgumentMode;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.legal.Warrant;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PurposeStatement;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.EvidenceLinks;
import io.github.metavacua.rule11.support.Fixtures;

/** Papers for the tests of the Akoma Ntoso renderer that the shared fixtures do not provide: they fill the alternatives of the model that the fixtures leave out. */
final class AknPapers {

  private AknPapers() { }

  private static Statement s(String text) { return Statement.of(text); }

  private static Header header(String id) {
    return new Header(new PaperId(id), PaperCategory.WRITTEN_MOTION, s("A fixture motion in a matter that does not exist"), Optional.of(new Court("The fixture court (a placeholder)")),
        s("Example v. Example (a placeholder)"), s("An unrepresented fixture (a placeholder)"), LocalDate.of(2000, 2, 29));
  }

  private static Body body(List<LegalContention> legal, Denials denials) {
    return new Body(new PurposeStatement(s("This paper is a test fixture.")), legal, List.of(), denials, List.of(), new NotRequired());
  }

  private static LegalContention contention(String id, int number, Warrant... warrants) {
    return new LegalContention(new ContentionId(id), number, ContentionKind.OTHER, Optional.empty(), s("The fixture contention " + id + " exists only to be typed."), List.of(warrants));
  }

  private static NonfrivolousArgument argument(ArgumentMode mode) {
    return new NonfrivolousArgument(mode, s("a nonfrivolous argument in the mode " + mode.name().toLowerCase(java.util.Locale.ROOT) + " for the fixture"), List.of());
  }

  private static EvidenceItem evidence(String id, String source) {
    return new EvidenceItem(new EvidenceId(id), EvidenceKind.COMPILED_FINDINGS, s("the fixture evidence " + id), URI.create(source), Optional.empty(), Optional.empty(), Optional.empty(), false);
  }

  private static UnsignedPaper<Frcp11> withFact(String paperId, FactualContention fact) {
    return UnsignedPaper.draft(new Frcp11(), header(paperId), new Body(new PurposeStatement(s("This paper is a test fixture.")), List.of(), List.of(fact), new Denials.None(), List.of(), new NotRequired()));
  }

  /**
   * A paper whose evidence is in the matter's directory, linked by a path from the root of the repository, as every link of the data is, and at a content-addressed name: the first
   * and the third are the same file, the third with a fragment.
   */
  static UnsignedPaper<Frcp11> evidenceInTheMatter() {
    return withFact("FX5", new FactualContention(new FactId("FX-V1"), 1, s("The fixture fact has three kinds of evidence."), new Evidenced(List.of(
        EvidenceLinks.of(evidence("EV-V1", AknSupport.MATTER_DIRECTORY + "evidence/fixture-findings.md")),
        EvidenceLinks.of(evidence("EV-V2", "ni:///sha-256;f4OxZX_x_FO5LcGBSKHWXfwtSx-j1ncoSt3SABJtkGk")),
        EvidenceLinks.of(evidence("EV-V3", AknSupport.MATTER_DIRECTORY + "evidence/fixture-findings.md#findings-1"))))));
  }

  /** A paper whose text has the characters that XML escapes, a character outside the Basic Multilingual Plane, and a link with a query that has the ones that a URI may have. */
  static UnsignedPaper<Frcp11> specialCharacters() {
    return withFact("FX6", new FactualContention(new FactId("FX-V2"), 1, s("A fact with <angle brackets> & \"double quotes\" and 'single quotes', an em dash — and a character outside the BMP: 😀."),
        new Evidenced(List.of(EvidenceLinks.of(evidence("EV-V4", "https://example.invalid/search?a=1&b='2'&c=3"))))));
  }

  /**
   * A paper of the shape of the repository's own certification: a purpose, a legal contention warranted by existing law and by an argument for extending
   * the law, one warranted by an argument for new law, a factual contention with two items of evidence, one that will likely have support, and the statement
   * that the paper denies nothing. The ids are the ids that the certification's paragraphs have. {@code roundtrip-original.akn.xml} is this paper as the
   * certification lays it out.
   */
  static UnsignedPaper<Frcp11> certificationShape() {
    LegalContention first = new LegalContention(new ContentionId("rule11b2_para_1"), 1, ContentionKind.CLAIM, Optional.of(s("The fixture rule extends.")),
        s("A fixture rule governs fixture conduct. The fixture conduct is within it."),
        List.of(new ExistingLaw(List.of(Fixtures.STATUTE)),
            new NonfrivolousArgument(ArgumentMode.EXTEND, s("a nonfrivolous argument for extending the fixture rule to automated fixtures."), List.of(Fixtures.CASE))));
    LegalContention second = new LegalContention(new ContentionId("rule11b2_para_2"), 2, ContentionKind.OTHER, Optional.of(s("The fixture law is new.")),
        s("The fixture law has no precedent."),
        List.of(new NonfrivolousArgument(ArgumentMode.ESTABLISH_NEW_LAW, s("a nonfrivolous argument for establishing new law."), List.of())));
    EvidenceItem findings = new EvidenceItem(new EvidenceId("EV-C1"), EvidenceKind.COMPILED_FINDINGS, s("the matter's findings 1 and 2"), URI.create(AknSupport.MATTER_DIRECTORY + "evidence/fixture-findings.md"),
        Optional.of("findings 1 and 2"), Optional.empty(), Optional.empty(), true);
    EvidenceItem terms = new EvidenceItem(new EvidenceId("EV-C2"), EvidenceKind.WEB_PAGE, s("the fixture terms"), URI.create("https://example.invalid/terms"), Optional.empty(), Optional.empty(), Optional.empty(), false);
    FactualContention evidenced = new FactualContention(new FactId("rule11b3_para_1"), 1, s("The fixture fact is stated in the fixture terms."),
        new Evidenced(List.of(EvidenceLinks.of(findings), EvidenceLinks.of(terms))));
    String what = "That the fixture log exists is specifically identified as likely to have evidentiary support after a reasonable opportunity for further investigation or discovery";
    FactualContention anticipated = new FactualContention(new FactId("rule11b3_para_2"), 2, s(what + "."),
        new Anticipated(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(new SourceRef("position 6", Optional.of(URI.create(AknSupport.MATTER_DIRECTORY + "evidence/fixture-findings.md"))))));
    Body body = new Body(new PurposeStatement(s("This paper is arranged after Rule 11(b). It is a test fixture and makes no representation about any real matter.")), List.of(first, second),
        List.of(evidenced, anticipated), new Denials.NoneStated(s("No pleading to which this paper responds has been served, and it denies no factual contention of any party.")), List.of(), new NotRequired());
    Header header = new Header(new PaperId("FX7"), PaperCategory.OTHER_PAPER, s("A fixture certification under Rule 11(b)"), Optional.of(new Court("The fixture court (a placeholder)")),
        s("Example v. Example (a placeholder)"), s("A. Fixture, unrepresented party (a placeholder)"), LocalDate.of(2000, 1, 1));
    return UnsignedPaper.draft(new Frcp11(), header, body);
  }

  /** A paper that states that it denies nothing: (b)(4) holds the statement and no denial. */
  static UnsignedPaper<Frcp11> noDenialsStated() {
    return UnsignedPaper.draft(new Frcp11(), header("FX2"), body(List.of(), new Denials.NoneStated(s("No pleading to which this fixture responds has been served."))));
  }

  /** A paper whose only legal contention is warranted by existing law alone. */
  static UnsignedPaper<Frcp11> existingLawOnly() {
    return UnsignedPaper.draft(new Frcp11(), header("FX3"), body(List.of(contention("FX-E1", 1, new ExistingLaw(List.of(Fixtures.STATUTE, Fixtures.CASE)))), new Denials.None()));
  }

  /** A paper with a legal contention for each way the rule has of warranting one by argument, and one that combines an argument for extending with one for new law. */
  static UnsignedPaper<Frcp11> everyMode() {
    return UnsignedPaper.draft(new Frcp11(), header("FX4"), body(List.of(
        contention("FX-M1", 1, argument(ArgumentMode.EXTEND)),
        contention("FX-M2", 2, argument(ArgumentMode.MODIFY)),
        contention("FX-M3", 3, argument(ArgumentMode.REVERSE)),
        contention("FX-M4", 4, argument(ArgumentMode.ESTABLISH_NEW_LAW)),
        contention("FX-M5", 5, argument(ArgumentMode.EXTEND), argument(ArgumentMode.ESTABLISH_NEW_LAW)),
        contention("FX-M6", 6, new ExistingLaw(List.of(Fixtures.STATUTE)), argument(ArgumentMode.MODIFY))), new Denials.None()));
  }
}
