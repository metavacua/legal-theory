package io.github.metavacua.rule11.persistence;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.github.metavacua.rule11.domain.denial.BeliefOrLackOfInformation;
import io.github.metavacua.rule11.domain.denial.Denial;
import io.github.metavacua.rule11.domain.denial.DenialId;
import io.github.metavacua.rule11.domain.denial.Denials;
import io.github.metavacua.rule11.domain.denial.WarrantedOnEvidence;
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
import io.github.metavacua.rule11.domain.legal.Authority;
import io.github.metavacua.rule11.domain.legal.AuthorityId;
import io.github.metavacua.rule11.domain.legal.AuthorityKind;
import io.github.metavacua.rule11.domain.legal.ContentionId;
import io.github.metavacua.rule11.domain.legal.ContentionKind;
import io.github.metavacua.rule11.domain.legal.ExistingLaw;
import io.github.metavacua.rule11.domain.legal.LegalContention;
import io.github.metavacua.rule11.domain.legal.NonfrivolousArgument;
import io.github.metavacua.rule11.domain.paper.Body;
import io.github.metavacua.rule11.domain.paper.ContentionRef;
import io.github.metavacua.rule11.domain.paper.Court;
import io.github.metavacua.rule11.domain.paper.Header;
import io.github.metavacua.rule11.domain.paper.LinkBasis;
import io.github.metavacua.rule11.domain.paper.PaperId;
import io.github.metavacua.rule11.domain.paper.PurposeStatement;
import io.github.metavacua.rule11.domain.paper.Reference;
import io.github.metavacua.rule11.domain.paper.SignedPaper;
import io.github.metavacua.rule11.domain.paper.SupportsLink;
import io.github.metavacua.rule11.domain.paper.UnsignedPaper;
import io.github.metavacua.rule11.domain.regime.Frcp11;
import io.github.metavacua.rule11.domain.regime.PaperCategory;
import io.github.metavacua.rule11.domain.signature.Affidavit;
import io.github.metavacua.rule11.domain.signature.AttorneyOfRecord;
import io.github.metavacua.rule11.domain.signature.ContactDetails;
import io.github.metavacua.rule11.domain.signature.NotRequired;
import io.github.metavacua.rule11.domain.signature.Signature;
import io.github.metavacua.rule11.domain.signature.UnrepresentedParty;
import io.github.metavacua.rule11.domain.signature.Verification;
import io.github.metavacua.rule11.domain.signature.Verified;
import io.github.metavacua.rule11.shared.Sha256;
import io.github.metavacua.rule11.shared.Statement;
import io.github.metavacua.rule11.support.EvidenceLinks;

/**
 * Papers for the persistence tests, which are not any real matter: every text says that it is a fixture. They use what the shared {@code Fixtures} do not:
 * links of all three bases, references between contentions of every kind, a statement of no denials, every other value of the vocabularies, a locator, a derivation, topics, a copy held in the repository. A paper
 * made by {@link #unsigned(String)} gives every row an id that starts with the paper's id, so that several papers can be in one database. The authorities and
 * the items of evidence have the same ids in every paper, as the store shares them.
 */
public final class PersistenceFixtures {

  private PersistenceFixtures() { }

  private static Statement s(String text) { return Statement.of(text); }

  public static final Authority STATUTE = new Authority(new AuthorityId("AU-PF1"), AuthorityKind.STATUTE, "Persistence Fixture Code section 1 (a placeholder)", Optional.empty());
  public static final Authority CASE = new Authority(new AuthorityId("AU-PF2"), AuthorityKind.CASE, "Persistence v. Fixture, 2 F. Supp. 2 (a placeholder)",
      Optional.of(URI.create("https://example.invalid/persistence-v-fixture")));
  public static final EvidenceItem PAGE = new EvidenceItem(new EvidenceId("EV-PF1"), EvidenceKind.WEB_PAGE, s("the persistence fixture page"), URI.create("https://example.invalid/pf-page"), Optional.empty(),
      Optional.of(LocalDate.of(2000, 1, 2)), Optional.empty(), false);
  public static final EvidenceItem ARCHIVE = new EvidenceItem(new EvidenceId("EV-PF2"), EvidenceKind.RECORD_ARCHIVE, s("the persistence fixture archive"),
      URI.create("ni:///sha-256;persistence-fixture"), Optional.of("table responses"), Optional.empty(), Optional.of(new Sha256("a".repeat(64))), true);

  /** The signer's account of the inquiry, as the unsigned fixture gives it. */
  public static final Statement INQUIRY = s("The signer read the fixture record and asked the fixture witness before presenting this paper (a placeholder).");

  /**
   * An unsigned pleading with every part of Rule 11(b): both warrants, both supports, both bases of denial, a verification, the signer's account of the inquiry, three links and two
   * references (the second and the third factual contention each name the first).
   */
  public static UnsignedPaper<Frcp11> unsigned(String id) {
    return UnsignedPaper.draft(new Frcp11(), header(id, PaperCategory.PLEADING, COURT), body(id, new Verified(new Affidavit("A. Declarant (a placeholder)", s("The declarant states that this is a fixture."))),
        denials(id), Optional.of(INQUIRY)));
  }

  /** The same paper, not verified, with a statement that it denies nothing and no account of the inquiry, signed by an attorney of record and an unrepresented party. */
  public static SignedPaper<Frcp11> signed(String id) {
    UnsignedPaper<Frcp11> paper = UnsignedPaper.draft(new Frcp11(), header(id, PaperCategory.PLEADING, COURT),
        body(id, new NotRequired(), new Denials.NoneStated(s("This fixture denies no factual contention.")), Optional.empty()));
    return paper.sign(new Signature(List.of(
        new AttorneyOfRecord("A. Fixture (a placeholder)", new ContactDetails("1 Fixture Way (not an address)", "attorney@example.invalid", "+0 000 000 0001")),
        new UnrepresentedParty("B. Fixture (a placeholder)", new ContactDetails("2 Fixture Way (not an address)", "party@example.invalid", "+0 000 000 0002"))),
        LocalDate.of(2000, 1, 3), Sha256.of(id)));
  }

  /** A paper with nothing under (b)(2), (b)(3) and (b)(4), not verified, with no statement about denials. */
  public static UnsignedPaper<Frcp11> smallest(String id) {
    return UnsignedPaper.draft(new Frcp11(), header(id, PaperCategory.OTHER_PAPER, Optional.empty()),
        new Body(new PurposeStatement(s("A fixture paper.")), List.of(), List.of(), new Denials.None(), List.of(), new NotRequired()));
  }

  /**
   * A written motion that uses the values the other fixtures do not: the other kind of contention, other modes, other kinds of authority and evidence, and a reference of every
   * combination of the two kinds of contention (a legal contention names a legal one and a factual one, a factual contention names a factual one and a legal one).
   */
  public static UnsignedPaper<Frcp11> rich() {
    Authority constitution = new Authority(new AuthorityId("AU-PF3"), AuthorityKind.CONSTITUTION, "The Fixture Constitution article 1 (a placeholder)", Optional.empty());
    Authority rule = new Authority(new AuthorityId("AU-PF4"), AuthorityKind.RULE, "Fixture Rule 4 (a placeholder)", Optional.of(URI.create("https://example.invalid/rule-4")));
    Authority secondary = new Authority(new AuthorityId("AU-PF5"), AuthorityKind.SECONDARY, "A Fixture Treatise (a placeholder)", Optional.empty());
    EvidenceItem findings = new EvidenceItem(new EvidenceId("EV-PF3"), EvidenceKind.COMPILED_FINDINGS, s("the fixture findings"), URI.create("evidence/fixture-findings.md"), Optional.of("findings 1 and 2"),
        Optional.empty(), Optional.empty(), true);
    EvidenceItem position = new EvidenceItem(new EvidenceId("EV-PF4"), EvidenceKind.AUTHOR_POSITION, s("the fixture position"), URI.create("evidence/fixture-position.md"), Optional.empty(),
        Optional.of(LocalDate.of(2000, 2, 29)), Optional.empty(), true);
    EvidenceItem statement = new EvidenceItem(new EvidenceId("EV-PF5"), EvidenceKind.SECONDARY_STATEMENT, s("the fixture statement"), URI.create("https://example.invalid/statement"), Optional.empty(),
        Optional.empty(), Optional.empty(), false);
    EvidenceItem excerpts = new EvidenceItem(new EvidenceId("EV-PF6"), EvidenceKind.DOCUMENT_EXCERPTS, s("the fixture excerpts"), URI.create("evidence/fixture-excerpts.md"), Optional.of("page 3"),
        Optional.of(LocalDate.of(1999, 12, 31)), Optional.of(new Sha256("0123456789abcdef".repeat(4))), true);

    LegalContention c1 = new LegalContention(new ContentionId("RICH-L1"), 1, ContentionKind.OTHER, Optional.of(s("An other legal contention.")), s("The other legal contention exists only to be stored."),
        List.of(new NonfrivolousArgument(ArgumentMode.MODIFY, s("a nonfrivolous argument for modifying the fixture rule"), List.of(constitution, rule, secondary))));
    LegalContention c2 = new LegalContention(new ContentionId("RICH-L2"), 2, ContentionKind.CLAIM, Optional.empty(), s("The second legal contention exists only to be stored."),
        List.of(new NonfrivolousArgument(ArgumentMode.REVERSE, s("a nonfrivolous argument for reversing the fixture case"), List.of(CASE)), new ExistingLaw(List.of(constitution))));
    FactualContention f1 = new FactualContention(new FactId("RICH-F1"), 1, s("The first rich fact has four items of evidence."),
        new Evidenced(List.of(new EvidenceLink(findings, Optional.of(s("findings 1 and 2, read as stated"))), EvidenceLinks.of(position), EvidenceLinks.of(statement), EvidenceLinks.of(excerpts))));
    FactualContention f2 = new FactualContention(new FactId("RICH-F2"), 2, s("The second rich fact is identified, and its source has no link."),
        new Anticipated(Optional.of(s("the rich fixture identification")), Optional.empty(), Optional.empty(), Optional.of(new SourceRef("the evidence to be gathered", Optional.empty()))));
    FactualContention f3 = new FactualContention(new FactId("RICH-F3"), 3, s("The third rich fact is identified, says what, and says how it will be pursued, and its source has a link."),
        new Anticipated(Optional.of(s("more of the same")), Optional.empty(), Optional.of(s("by a subpoena")), Optional.of(new SourceRef("position 7", Optional.of(URI.create("evidence/fixture-seven.md"))))));
    Body body = new Body(new PurposeStatement(s("A rich fixture paper.")), List.of(c1, c2), List.of(f1, f2, f3), new Denials.NoneStated(s("This rich fixture denies no factual contention.")),
        List.of(new SupportsLink(c1.id(), f1.id(), LinkBasis.SHARED_SOURCE), new SupportsLink(c1.id(), f3.id(), LinkBasis.AUTHOR_STATED), new SupportsLink(c2.id(), f2.id(), LinkBasis.PROPOSED),
            new SupportsLink(c2.id(), f1.id(), LinkBasis.PROPOSED)), new NotRequired(), Optional.empty(),
        Set.of(new Reference(new ContentionRef.Legal(c2.id()), new ContentionRef.Legal(c1.id())), new Reference(new ContentionRef.Factual(f2.id()), new ContentionRef.Factual(f1.id())),
            new Reference(new ContentionRef.Legal(c1.id()), new ContentionRef.Factual(f3.id())), new Reference(new ContentionRef.Factual(f3.id()), new ContentionRef.Legal(c2.id()))));
    return UnsignedPaper.draft(new Frcp11(), header("RICH", PaperCategory.WRITTEN_MOTION, COURT), body);
  }

  private static final Optional<Court> COURT = Optional.of(new Court("The fixture court (a placeholder)"));

  private static Header header(String id, PaperCategory category, Optional<Court> court) {
    return new Header(new PaperId(id), category, s("A persistence fixture in a matter that does not exist"), court,
        s("Example v. Example (a placeholder)"), s("A. Fixture, attorney of record (a placeholder)"), LocalDate.of(2000, 1, 1));
  }

  private static Body body(String id, Verification verification, Denials denials, Optional<Statement> inquiry) {
    LegalContention l1 = new LegalContention(new ContentionId(id + "-L1"), 1, ContentionKind.CLAIM, Optional.of(s("The first fixture claim.")), s("The first fixture claim exists only to be stored."),
        List.of(new ExistingLaw(List.of(STATUTE, CASE)),
            new NonfrivolousArgument(ArgumentMode.EXTEND, s("a nonfrivolous argument for extending the fixture statute to the fixture facts"), List.of(CASE))));
    LegalContention l2 = new LegalContention(new ContentionId(id + "-L2"), 2, ContentionKind.DEFENSE, Optional.empty(), s("The second fixture defense exists only to be stored."),
        List.of(new NonfrivolousArgument(ArgumentMode.ESTABLISH_NEW_LAW, s("a nonfrivolous argument for establishing new law in the fixture court"), List.of())));
    FactualContention f1 = new FactualContention(new FactId(id + "-F1"), 1, s("The first fixture fact has evidence."),
        new Evidenced(List.of(EvidenceLinks.of(PAGE), new EvidenceLink(ARCHIVE, Optional.of(s("SELECT 1 (a placeholder query)"))))), Set.of("restraint"));
    FactualContention f2 = new FactualContention(new FactId(id + "-F2"), 2, s("The second fixture fact is identified."),
        new Anticipated(Optional.of(s("the fixture report")), Optional.of(s("an expert is retained")), Optional.of(s("a report is requested")),
            Optional.of(new SourceRef("position 6", Optional.of(URI.create("evidence/fixture.md"))))), Set.of("disclosure", "evidence"));
    FactualContention f3 = new FactualContention(new FactId(id + "-F3"), 3, s("The third fixture fact is identified by its own sentence, and states nothing more and no source."),
        new Anticipated(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()));
    List<SupportsLink> links = List.of(new SupportsLink(l1.id(), f1.id(), LinkBasis.SHARED_SOURCE), new SupportsLink(l1.id(), f2.id(), LinkBasis.AUTHOR_STATED),
        new SupportsLink(l2.id(), f3.id(), LinkBasis.PROPOSED));
    Set<Reference> references = Set.of(new Reference(new ContentionRef.Factual(f2.id()), new ContentionRef.Factual(f1.id())),
        new Reference(new ContentionRef.Factual(f3.id()), new ContentionRef.Factual(f1.id())));
    return new Body(new PurposeStatement(s("A fixture paper.")), List.of(l1, l2), List.of(f1, f2, f3), denials, links, verification, inquiry, references);
  }

  private static Denials denials(String id) {
    Denial d1 = new Denial(new DenialId(id + "-D1"), s("The first fixture denial is warranted."), new WarrantedOnEvidence(List.of(EvidenceLinks.of(PAGE), new EvidenceLink(ARCHIVE, Optional.empty()))));
    Denial d2 = new Denial(new DenialId(id + "-D2"), s("The second fixture denial rests on belief."),
        new BeliefOrLackOfInformation(s("the fixture cannot know the second allegation")));
    return new Denials.Some(List.of(d1, d2));
  }
}
